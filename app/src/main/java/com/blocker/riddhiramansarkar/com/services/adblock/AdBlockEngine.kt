package com.blocker.riddhiramansarkar.com.services.adblock

class AdBlockEngine {
    companion object {
        init {
            try {
                System.loadLibrary("rust_adblock_jni")
            } catch (e: UnsatisfiedLinkError) {
                e.printStackTrace()
            }
        }
    }

    external fun nativeInitEngine(): Long
    external fun nativeShouldBlock(
        enginePtr: Long,
        url: String,
        sourceUrl: String,
        requestType: String
    ): Boolean
    external fun nativeGetCosmeticCss(enginePtr: Long, url: String): String
    external fun nativeDestroyEngine(enginePtr: Long)
    external fun nativeStartVpnTunnel(
        tunFd: Int,
        upstreamDns: String,
        enginePtr: Long,
        callback: Any
    )
    external fun nativeStopVpnTunnel()
}
