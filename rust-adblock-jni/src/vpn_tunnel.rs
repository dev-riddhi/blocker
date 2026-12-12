use std::collections::HashMap;
use std::io::{Read, Write};
use std::net::{SocketAddr, TcpStream, UdpSocket};
#[cfg(unix)]
use std::os::unix::io::{AsRawFd, FromRawFd};
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, Instant};

use adblock::Engine;
use adblock::request::Request;
use jni::JavaVM;
use jni::objects::{GlobalRef, JValue};
use smoltcp::iface::{Config, Interface, SocketHandle, SocketSet};
use smoltcp::phy::{Device, DeviceCapabilities, Medium, RxToken, TxToken};
use smoltcp::socket::tcp::{self, State as TcpState};
use smoltcp::socket::udp::{self, PacketMetadata};
use smoltcp::time::Instant as SmolInstant;
use smoltcp::wire::{IpAddress, IpCidr, IpEndpoint};

pub static TUNNEL_RUNNING: AtomicBool = AtomicBool::new(false);

struct TunRxToken(Vec<u8>);
impl RxToken for TunRxToken {
    fn consume<R, F>(self, f: F) -> R
    where
        F: FnOnce(&[u8]) -> R,
    {
        f(&self.0)
    }
}

#[cfg(unix)]
struct TunTxToken(i32);
#[cfg(unix)]
impl TxToken for TunTxToken {
    fn consume<R, F>(self, len: usize, f: F) -> R
    where
        F: FnOnce(&mut [u8]) -> R,
    {
        let mut buf = vec![0u8; len];
        let res = f(&mut buf);
        unsafe {
            libc::write(self.0, buf.as_ptr() as *const libc::c_void, len);
        }
        res
    }
}

#[cfg(unix)]
struct TunDevice {
    fd: i32,
    mtu: usize,
}

#[cfg(unix)]
impl TunDevice {
    fn new(fd: i32, mtu: usize) -> Self {
        unsafe {
            let flags = libc::fcntl(fd, libc::F_GETFL);
            libc::fcntl(fd, libc::F_SETFL, flags | libc::O_NONBLOCK);
        }
        Self { fd, mtu }
    }
}

#[cfg(unix)]
impl Device for TunDevice {
    type RxToken<'a> = TunRxToken where Self: 'a;
    type TxToken<'a> = TunTxToken where Self: 'a;

    fn receive(&mut self, _timestamp: SmolInstant) -> Option<(Self::RxToken<'_>, Self::TxToken<'_>)> {
        let mut buf = vec![0u8; self.mtu + 64];
        let n = unsafe { libc::read(self.fd, buf.as_mut_ptr() as *mut libc::c_void, buf.len()) };
        if n > 0 {
            buf.truncate(n as usize);
            Some((TunRxToken(buf), TunTxToken(self.fd)))
        } else {
            None
        }
    }

    fn transmit(&mut self, _timestamp: SmolInstant) -> Option<Self::TxToken<'_>> {
        Some(TunTxToken(self.fd))
    }

    fn capabilities(&self) -> DeviceCapabilities {
        let mut caps = DeviceCapabilities::default();
        caps.medium = Medium::Ip;
        caps.max_transmission_unit = self.mtu;
        caps
    }
}

struct TcpRelay {
    stream: Option<TcpStream>,
    inspected: bool,
    blocked: bool,
    dest_addr: SocketAddr,
    last_active: Instant,
}

#[cfg(unix)]
fn connect_protected_tcp(jvm: &JavaVM, callback: &GlobalRef, addr: SocketAddr) -> Option<TcpStream> {
    let fd = unsafe { libc::socket(libc::AF_INET, libc::SOCK_STREAM, 0) };
    if fd < 0 {
        return None;
    }
    if !protect_fd(jvm, callback, fd) {
        unsafe { libc::close(fd); }
        return None;
    }
    if let SocketAddr::V4(v4) = addr {
        let sa = libc::sockaddr_in {
            sin_family: libc::AF_INET as libc::sa_family_t,
            sin_port: v4.port().to_be(),
            sin_addr: libc::in_addr {
                s_addr: u32::from_ne_bytes(v4.ip().octets()),
            },
            sin_zero: [0; 8],
        };
        let res = unsafe {
            libc::connect(
                fd,
                &sa as *const libc::sockaddr_in as *const libc::sockaddr,
                std::mem::size_of::<libc::sockaddr_in>() as libc::socklen_t,
            )
        };
        if res < 0 {
            unsafe { libc::close(fd); }
            return None;
        }
        let stream = unsafe { TcpStream::from_raw_fd(fd) };
        let _ = stream.set_nonblocking(true);
        return Some(stream);
    }
    unsafe { libc::close(fd); }
    None
}

fn protect_fd(jvm: &JavaVM, callback: &GlobalRef, fd: i32) -> bool {
    if let Ok(mut env) = jvm.attach_current_thread() {
        if let Ok(res) = env.call_method(
            callback.as_obj(),
            "protectSocket",
            "(I)Z",
            &[JValue::Int(fd)],
        ) {
            return res.z().unwrap_or(false);
        }
    }
    false
}

fn notify_blocked(jvm: &JavaVM, callback: &GlobalRef, domain: &str, url: &str, req_type: &str) {
    if let Ok(mut env) = jvm.attach_current_thread() {
        if let (Ok(j_dom), Ok(j_url), Ok(j_type)) = (
            env.new_string(domain),
            env.new_string(url),
            env.new_string(req_type),
        ) {
            let _ = env.call_method(
                callback.as_obj(),
                "onBlocked",
                "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V",
                &[
                    JValue::Object(&j_dom),
                    JValue::Object(&j_url),
                    JValue::Object(&j_type),
                ],
            );
        }
    }
}

fn check_adblock(engine: &Engine, url: &str, req_type: &str) -> bool {
    if let Ok(req) = Request::new(url, url, req_type, "") {
        let res = engine.check_network_request(&req);
        return res.filter.is_some();
    }
    false
}

fn extract_tls_sni(data: &[u8]) -> Option<String> {
    if data.len() < 43 || data[0] != 0x16 {
        return None;
    }
    // TLS record header (5 bytes) + Handshake header (4 bytes) + ClientHello version (2) + random (32) = 43
    let mut pos = 43;
    if pos >= data.len() {
        return None;
    }
    let session_id_len = data[pos] as usize;
    pos += 1 + session_id_len;
    if pos + 2 > data.len() {
        return None;
    }
    let cipher_suites_len = u16::from_be_bytes([data[pos], data[pos + 1]]) as usize;
    pos += 2 + cipher_suites_len;
    if pos + 1 > data.len() {
        return None;
    }
    let comp_methods_len = data[pos] as usize;
    pos += 1 + comp_methods_len;
    if pos + 2 > data.len() {
        return None;
    }
    let extensions_len = u16::from_be_bytes([data[pos], data[pos + 1]]) as usize;
    pos += 2;
    let end = (pos + extensions_len).min(data.len());
    while pos + 4 <= end {
        let ext_type = u16::from_be_bytes([data[pos], data[pos + 1]]);
        let ext_len = u16::from_be_bytes([data[pos + 2], data[pos + 3]]) as usize;
        pos += 4;
        if ext_type == 0x0000 && pos + ext_len <= end {
            // SNI extension
            if pos + 5 <= end {
                let name_len = u16::from_be_bytes([data[pos + 3], data[pos + 4]]) as usize;
                if pos + 5 + name_len <= end {
                    if let Ok(sni) = std::str::from_utf8(&data[pos + 5..pos + 5 + name_len]) {
                        return Some(sni.to_string());
                    }
                }
            }
            return None;
        }
        pos += ext_len;
    }
    None
}

fn extract_http_host_and_path(data: &[u8]) -> Option<(String, String)> {
    let text = std::str::from_utf8(data).ok()?;
    let mut lines = text.lines();
    let first_line = lines.next()?;
    let mut parts = first_line.split_whitespace();
    let method = parts.next()?;
    if !matches!(method, "GET" | "POST" | "HEAD" | "PUT" | "DELETE" | "OPTIONS" | "CONNECT" | "PATCH") {
        return None;
    }
    let path = parts.next().unwrap_or("/").to_string();
    for line in lines {
        if line.is_empty() {
            break;
        }
        if let Some((k, v)) = line.split_once(':') {
            if k.eq_ignore_ascii_case("host") {
                let host = v.trim().split(':').next().unwrap_or("").to_string();
                if !host.is_empty() {
                    return Some((host, path));
                }
            }
        }
    }
    None
}

fn extract_dns_domain(data: &[u8]) -> Option<String> {
    if data.len() < 12 {
        return None;
    }
    let mut pos = 12;
    let mut labels = Vec::new();
    while pos < data.len() {
        let len = data[pos] as usize;
        if len == 0 {
            break;
        }
        pos += 1;
        if pos + len > data.len() {
            return None;
        }
        if let Ok(label) = std::str::from_utf8(&data[pos..pos + len]) {
            labels.push(label);
        }
        pos += len;
    }
    if labels.is_empty() {
        None
    } else {
        Some(labels.join("."))
    }
}

fn build_blocked_dns_response(query: &[u8]) -> Vec<u8> {
    if query.len() < 12 {
        return Vec::new();
    }
    let mut resp = query.to_vec();
    // Standard response, NXDOMAIN (rcode = 3)
    resp[2] = 0x81;
    resp[3] = 0x83;
    resp[6] = 0x00;
    resp[7] = 0x00;
    resp
}

#[cfg(unix)]
pub fn run_vpn_tunnel(
    tun_fd: i32,
    upstream_dns: &str,
    engine_ptr: i64,
    jvm: JavaVM,
    callback: GlobalRef,
) {
    if engine_ptr == 0 {
        return;
    }
    let engine = unsafe { &*(engine_ptr as *const Engine) };
    TUNNEL_RUNNING.store(true, Ordering::SeqCst);

    let mut device = TunDevice::new(tun_fd, 1500);
    let mut config = Config::new(smoltcp::wire::HardwareAddress::Ip);
    config.random_seed = 0x1234_5678;

    let mut iface = Interface::new(config, &mut device, SmolInstant::now());
    iface.set_any_ip(true);
    iface.update_ip_addrs(|addrs| {
        let _ = addrs.push(IpCidr::new(IpAddress::v4(10, 1, 10, 1), 24));
    });
    let _ = iface
        .routes_mut()
        .add_default_ipv4_route(smoltcp::wire::Ipv4Address::new(10, 1, 10, 1));

    let mut sockets = SocketSet::new(vec![]);

    // UDP DNS socket on 10.1.10.1:53
    let udp_rx_meta = vec![PacketMetadata::EMPTY; 32];
    let udp_tx_meta = vec![PacketMetadata::EMPTY; 32];
    let mut dns_socket = udp::Socket::new(
        udp::PacketBuffer::new(udp_rx_meta, vec![0; 65535]),
        udp::PacketBuffer::new(udp_tx_meta, vec![0; 65535]),
    );
    let _ = dns_socket.bind(IpEndpoint::new(IpAddress::v4(10, 1, 10, 1), 53));
    let dns_handle = sockets.add(dns_socket);

    // Pool of TCP sockets for HTTP (:80) and HTTPS (:443)
    let mut tcp_handles: Vec<(SocketHandle, u16)> = Vec::new();
    for i in 0..80 {
        let rx_buf = tcp::SocketBuffer::new(vec![0; 16384]);
        let tx_buf = tcp::SocketBuffer::new(vec![0; 16384]);
        let mut sock = tcp::Socket::new(rx_buf, tx_buf);
        let port = if i < 64 { 443 } else { 80 };
        let _ = sock.listen(port);
        tcp_handles.push((sockets.add(sock), port));
    }

    let mut relays: HashMap<SocketHandle, TcpRelay> = HashMap::new();
    let upstream_dns_addr = format!("{}:53", upstream_dns);

    while TUNNEL_RUNNING.load(Ordering::SeqCst) {
        let now = SmolInstant::now();
        iface.poll(now, &mut device, &mut sockets);

        // 1. Handle DNS queries
        {
            let dns_sock = sockets.get_mut::<udp::Socket>(dns_handle);
            while let Ok((data, endpoint)) = dns_sock.recv() {
                if let Some(domain) = extract_dns_domain(data) {
                    let url = format!("http://{}/", domain);
                    if check_adblock(engine, &url, "other") {
                        let resp = build_blocked_dns_response(data);
                        let _ = dns_sock.send_slice(&resp, endpoint);
                        notify_blocked(&jvm, &callback, &domain, &url, "dns");
                    } else if let Ok(udp) = UdpSocket::bind("0.0.0.0:0") {
                        if protect_fd(&jvm, &callback, udp.as_raw_fd()) {
                            let _ = udp.set_read_timeout(Some(Duration::from_millis(1500)));
                            if udp.send_to(data, &upstream_dns_addr).is_ok() {
                                let mut buf = [0u8; 1500];
                                if let Ok((n, _)) = udp.recv_from(&mut buf) {
                                    let _ = dns_sock.send_slice(&buf[..n], endpoint);
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Handle TCP connections (HTTP :80 / HTTPS :443 SNI)
        for &(handle, listen_port) in &tcp_handles {
            let sock = sockets.get_mut::<tcp::Socket>(handle);

            if sock.state() == TcpState::Closed {
                relays.remove(&handle);
                let _ = sock.listen(listen_port);
                continue;
            }

            if sock.state() == TcpState::CloseWait {
                sock.close();
                relays.remove(&handle);
                continue;
            }

            if sock.can_recv() {
                let mut buf = [0u8; 8192];
                if let Ok(n) = sock.recv_slice(&mut buf) {
                    if n > 0 {
                        let data = &buf[..n];
                        let relay = relays.entry(handle).or_insert_with(|| {
                            let local = sock.local_endpoint().unwrap_or_else(|| IpEndpoint::new(IpAddress::v4(0, 0, 0, 0), 443));
                            let dest_ip = match local.addr {
                                IpAddress::Ipv4(v4) => std::net::IpAddr::V4(v4.into()),
                            };
                            TcpRelay {
                                stream: None,
                                inspected: false,
                                blocked: false,
                                dest_addr: SocketAddr::new(dest_ip, local.port),
                                last_active: Instant::now(),
                            }
                        });
                        relay.last_active = Instant::now();

                        if !relay.inspected {
                            relay.inspected = true;
                            if let Some(sni) = extract_tls_sni(data) {
                                let url = format!("https://{}/", sni);
                                if check_adblock(engine, &url, "xmlhttprequest") {
                                    relay.blocked = true;
                                    sock.abort();
                                    notify_blocked(&jvm, &callback, &sni, &url, "https");
                                    continue;
                                }
                            } else if let Some((host, path)) = extract_http_host_and_path(data) {
                                let url = format!("http://{}{}", host, path);
                                if check_adblock(engine, &url, "xmlhttprequest") {
                                    relay.blocked = true;
                                    let _ = sock.send_slice(b"HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n");
                                    sock.close();
                                    notify_blocked(&jvm, &callback, &host, &url, "http");
                                    continue;
                                }
                            }

                            if let Some(stream) = connect_protected_tcp(&jvm, &callback, relay.dest_addr) {
                                relay.stream = Some(stream);
                            }
                        }

                        if let Some(ref mut stream) = relay.stream {
                            let _ = stream.write_all(data);
                        }
                    }
                }
            }

            if let Some(relay) = relays.get_mut(&handle) {
                if let Some(ref mut stream) = relay.stream {
                    if sock.can_send() {
                        let mut buf = [0u8; 8192];
                        match stream.read(&mut buf) {
                            Ok(0) => {
                                sock.close();
                            }
                            Ok(n) => {
                                let _ = sock.send_slice(&buf[..n]);
                                relay.last_active = Instant::now();
                            }
                            Err(ref e) if e.kind() == std::io::ErrorKind::WouldBlock => {}
                            Err(_) => {
                                sock.close();
                            }
                        }
                    }
                }
            }
        }

        std::thread::sleep(Duration::from_millis(2));
    }

    TUNNEL_RUNNING.store(false, Ordering::SeqCst);
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_extract_dns_domain_and_nxdomain() {
        // Minimal DNS query for "ads.example.com"
        let mut query = vec![
            0x12, 0x34, // Transaction ID
            0x01, 0x00, // Standard query
            0x00, 0x01, // 1 question
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        ];
        query.extend_from_slice(&[3]);
        query.extend_from_slice(b"ads");
        query.extend_from_slice(&[7]);
        query.extend_from_slice(b"example");
        query.extend_from_slice(&[3]);
        query.extend_from_slice(b"com");
        query.push(0); // end of name
        query.extend_from_slice(&[0x00, 0x01, 0x00, 0x01]); // A IN

        assert_eq!(extract_dns_domain(&query), Some("ads.example.com".to_string()));

        let resp = build_blocked_dns_response(&query);
        assert_eq!(resp[2], 0x81);
        assert_eq!(resp[3], 0x83);
    }

    #[test]
    fn test_extract_http_host_and_path() {
        let req = b"GET /ads/banner.js HTTP/1.1\r\nHost: ads.example.com:80\r\nUser-Agent: test\r\n\r\n";
        assert_eq!(
            extract_http_host_and_path(req),
            Some(("ads.example.com".to_string(), "/ads/banner.js".to_string()))
        );
    }

    #[test]
    fn test_extract_tls_sni() {
        let sni = b"ads.example.com";
        let sni_len = sni.len() as u16;
        let mut ext = Vec::new();
        // Extension type 0x0000 (SNI)
        ext.extend_from_slice(&0x0000u16.to_be_bytes());
        ext.extend_from_slice(&(sni_len + 5).to_be_bytes());
        ext.extend_from_slice(&(sni_len + 3).to_be_bytes());
        ext.push(0x00); // host_name
        ext.extend_from_slice(&sni_len.to_be_bytes());
        ext.extend_from_slice(sni);

        let mut hello = vec![0x16, 0x03, 0x01, 0x00, 0x00]; // TLS record
        hello.extend_from_slice(&[0x01, 0x00, 0x00, 0x00]); // Handshake header
        hello.extend_from_slice(&[0x03, 0x03]); // TLS 1.2
        hello.extend_from_slice(&[0u8; 32]); // Random
        hello.push(0); // Session ID len
        hello.extend_from_slice(&[0x00, 0x02, 0x13, 0x01]); // Cipher suites
        hello.extend_from_slice(&[0x01, 0x00]); // Compression methods
        hello.extend_from_slice(&(ext.len() as u16).to_be_bytes());
        hello.extend_from_slice(&ext);

        assert_eq!(extract_tls_sni(&hello), Some("ads.example.com".to_string()));
    }

    #[test]
    fn test_normal_domains_are_not_blocked() {
        let engine = Engine::new_with_list_text("||doubleclick.net^\n||googlesyndication.com^\n");
        assert!(!check_adblock(&engine, "https://www.youtube.com/", "xmlhttprequest"));
        assert!(!check_adblock(&engine, "https://www.google.com/", "xmlhttprequest"));
        assert!(check_adblock(&engine, "https://ad.doubleclick.net/pixel", "xmlhttprequest"));
    }
}
