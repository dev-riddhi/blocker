package com.blocker.riddhiramansarkar.com.services.adblock

import com.blocker.riddhiramansarkar.com.services.adblock.AdBlockEngine
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class AdBlockEngineWrapper private constructor() {

    private val engine = AdBlockEngine()
    private val enginePtr = AtomicLong(0L)
    private val customRules = ConcurrentHashMap.newKeySet<String>()

    init {
        initEngine()
    }

    private fun initEngine() {
        try {
            val ptr = engine.nativeInitEngine()
            enginePtr.set(ptr)
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    fun startVpnTunnel(tunFd: Int, upstreamDns: String, callback: Any) {
        if (enginePtr.get() == 0L) {
            initEngine()
        }
        val ptr = enginePtr.get()
        if (ptr != 0L) {
            engine.nativeStartVpnTunnel(tunFd, upstreamDns, ptr, callback)
        } else {
            throw IllegalStateException("AdBlockEngine native pointer is 0 (library not loaded)")
        }
    }

    fun stopVpnTunnel() {
        try {
            engine.nativeStopVpnTunnel()
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    fun shouldBlock(
        url: String,
        sourceUrl: String = "",
        requestType: String = "xmlhttprequest"
    ): Boolean {
        val ptr = enginePtr.get()
        if (ptr != 0L) {
            try {
                if (engine.nativeShouldBlock(ptr, url, sourceUrl, requestType)) {
                    return true
                }
            } catch (e: Throwable) {
                e.printStackTrace()
            }
        }

        // Fallback or custom rules check
        return checkCustomRules(url)
    }

    fun shouldBlockHost(host: String): Boolean {
        val testUrl = if (host.startsWith("http://") || host.startsWith("https://")) {
            host
        } else {
            "https://$host/"
        }
        return shouldBlock(testUrl, sourceUrl = "", requestType = "xmlhttprequest")
    }

    fun getCosmeticCss(url: String): String {
        val ptr = enginePtr.get()
        if (ptr != 0L) {
            try {
                return engine.nativeGetCosmeticCss(ptr, url)
            } catch (e: Throwable) {
                e.printStackTrace()
            }
        }
        return ""
    }

    fun addCustomRule(ruleText: String) {
        val trimmed = ruleText.trim()
        if (trimmed.isNotEmpty()) {
            customRules.add(trimmed.lowercase())
        }
    }

    fun removeCustomRule(ruleText: String) {
        customRules.remove(ruleText.trim().lowercase())
    }

    fun clearCustomRules() {
        customRules.clear()
    }

    private fun checkCustomRules(url: String): Boolean {
        if (customRules.isEmpty()) return false
        val lowerUrl = url.lowercase()
        return customRules.any { rule ->
            val cleanRule = rule.removePrefix("||").removeSuffix("^").trim()
            if (cleanRule.isNotEmpty()) {
                lowerUrl.contains(cleanRule)
            } else {
                false
            }
        }
    }

    fun destroy() {
        val ptr = enginePtr.getAndSet(0L)
        if (ptr != 0L) {
            try {
                engine.nativeDestroyEngine(ptr)
            } catch (e: Throwable) {
                e.printStackTrace()
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AdBlockEngineWrapper? = null

        fun getInstance(): AdBlockEngineWrapper {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AdBlockEngineWrapper().also { INSTANCE = it }
            }
        }
    }
}
