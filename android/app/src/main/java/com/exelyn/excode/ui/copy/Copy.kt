package com.exelyn.excode.ui.copy

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Interface copy in the two languages the app ships. English is the source of
 * truth; the Indonesian column mirrors it key for key so nothing is left in
 * one language while the rest switches.
 */
enum class Lang(val code: String) {
    En("en"),
    Id("id"),
    ;

    companion object {
        fun of(tag: String?): Lang =
            if (tag?.lowercase()?.startsWith("id") == true) Id else En
    }
}

data class Copy(
    val lang: Lang,
    val apiHelp: String,
    val paste: String,
    val pasted: String,
    val saveConnect: String,
    val runShell: String,
    val quickMeta: String,
    val tplTitle: String,
    val tplSub: String,
    val provTitle: String,
    val provSub: String,
    val skipCli: String,
    val skipCliSub: String,
    val connectEnter: String,
    val templateTag: String,
    val panelTpl: String,
    val panelProv: String,
    val footerSkip: String,
    val footerBack: String,
    val footerNext: String,
    val engBinary: String,
    val engOnPath: String,
    val engTransport: String,
    val engAdvanced: String,
    val engConnecting: String,
    val engConnectingSub: String,
    val oneTapReady: String,
    val oneTapCli: String,
    val engNote: String,
    val available: String,
    val searchProviders: String,
    val noProvider: String,
    val modelLabel: String,
    val apiKey: String,
    val baseUrl: String,
    val showKey: String,
    val hideKey: String,
    val skipCliBody: String,
) {
    fun skipCliFor(agent: String): String = skipCliSub.replace("{agent}", agent)
    fun connecting(agent: String): String = engConnecting.replace("{agent}", agent)
    fun engineNote(agent: String, setup: String): String =
        engNote.replace("{agent}", agent).replace("{setup}", setup)

    companion object {
        val En = Copy(
            lang = Lang.En,
            apiHelp = "Don't have an API key? Get one here",
            paste = "Paste",
            pasted = "Pasted",
            saveConnect = "Save & Connect",
            runShell = "Run in Exelyn Shell",
            quickMeta = "LOCAL EXELYN SHELL",
            tplTitle = "Choose Agent Template",
            tplSub = "Pick the agent you want to run, then connect it to a provider or an existing CLI session.",
            provTitle = "Select Provider & API Key",
            provSub = "All providers are listed below. Open one to paste its API key, or keep your local CLI session.",
            skipCli = "Use existing CLI session",
            skipCliSub = "Skip API key \u00B7 {agent} runs on the local Exelyn Shell",
            connectEnter = "Connect & Enter Excode",
            templateTag = "template",
            panelTpl = "AGENT TEMPLATE",
            panelProv = "SELECT PROVIDER & API KEY",
            footerSkip = "Skip for now",
            footerBack = "Back",
            footerNext = "Enter ExCode",
            engBinary = "Binary",
            engOnPath = "ON PATH",
            engTransport = "Transport",
            engAdvanced = "Advanced transport",
            engConnecting = "Starting {agent}",
            engConnectingSub = "The built-in engine starts on its own. No keys, no extra setup.",
            oneTapReady = "1-click \u00B7 ready",
            oneTapCli = "1-click \u00B7 local CLI",
            engNote = "{agent} keeps its own provider, model and key settings. Run {setup} once in Exelyn Shell to configure them.",
            available = "AVAILABLE",
            searchProviders = "Search providers...",
            noProvider = "No provider found.",
            modelLabel = "Model",
            apiKey = "API Key",
            baseUrl = "Base URL",
            showKey = "Show API key",
            hideKey = "Hide API key",
            skipCliBody = "Skip API key \u00B7 already signed in on the local Exelyn Shell",
        )

        val Id = Copy(
            lang = Lang.Id,
            apiHelp = "Belum punya API key? Dapatkan di sini",
            paste = "Tempel",
            pasted = "Ditempel",
            saveConnect = "Simpan & Hubungkan",
            runShell = "Jalankan di Exelyn Shell",
            quickMeta = "EXELYN SHELL LOKAL",
            tplTitle = "Pilih Template Agent",
            tplSub = "Pilih agent yang ingin dijalankan, lalu hubungkan ke provider atau sesi CLI yang sudah ada.",
            provTitle = "Pilih Provider & API Key",
            provSub = "Semua provider tersedia di bawah. Buka salah satu untuk menempel API key, atau lanjutkan dengan sesi CLI lokal.",
            skipCli = "Gunakan sesi CLI yang sudah ada",
            skipCliSub = "Lewati API key \u00B7 {agent} berjalan di Exelyn Shell lokal",
            connectEnter = "Hubungkan & Masuk Excode",
            templateTag = "template",
            panelTpl = "TEMPLATE AGENT",
            panelProv = "PILIH PROVIDER & API KEY",
            footerSkip = "Lewati dulu",
            footerBack = "Kembali",
            footerNext = "Masuk Excode",
            engBinary = "Binary",
            engOnPath = "DI PATH",
            engTransport = "Transport",
            engAdvanced = "Transport lanjutan",
            engConnecting = "Menjalankan {agent}",
            engConnectingSub = "Engine bawaan berjalan otomatis. Tanpa key, tanpa setup tambahan.",
            oneTapReady = "1-klik \u00B7 siap",
            oneTapCli = "1-klik \u00B7 CLI lokal",
            engNote = "{agent} menyimpan sendiri pengaturan provider, model, dan key. Jalankan {setup} sekali di Exelyn Shell untuk mengaturnya.",
            available = "TERSEDIA",
            searchProviders = "Cari provider...",
            noProvider = "Provider tidak ditemukan.",
            modelLabel = "Model",
            apiKey = "API Key",
            baseUrl = "Base URL",
            showKey = "Tampilkan API key",
            hideKey = "Sembunyikan API key",
            skipCliBody = "Lewati API key \u00B7 sudah masuk di Exelyn Shell lokal",
        )

        fun of(lang: Lang): Copy = if (lang == Lang.Id) Id else En
    }
}

val LocalCopy = staticCompositionLocalOf { Copy.En }
