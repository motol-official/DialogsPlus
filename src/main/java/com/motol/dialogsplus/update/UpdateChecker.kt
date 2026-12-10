package com.motol.dialogsplus.update

import com.google.gson.JsonParser
import com.motol.dialogsplus.config.ConfigManager
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.util.concurrent.TimeUnit

class UpdateChecker(
    private val plugin: JavaPlugin,
    private val config: ConfigManager,
    private val jarFile: File
) : Listener {
    private class Release(val number: String, val fileUrl: String?, val sha512: String?)

    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    private val stateFile = File(plugin.dataFolder, "notifier.yml")
    private var task: ScheduledTask? = null

    @Volatile
    private var announced: String? = null

    @Volatile
    private var latestRelease: Release? = null

    @Volatile
    private var stagedVersion: String? = null

    @Volatile
    private var downloading: Boolean = false

    @Volatile
    var enabled: Boolean = config.updateEnabled
        private set

    @Volatile
    var autoDownload: Boolean = config.updateAutoDownload
        private set

    @Volatile
    var latestVersion: String? = null
        private set

    @Volatile
    var latestUrl: String? = null
        private set

    init {
        loadState()
    }

    fun start() {
        stop()
        if (!enabled) {
            return
        }
        val seconds = config.updateIntervalHours.coerceAtLeast(1).toLong() * 3600L
        task = plugin.server.asyncScheduler.runAtFixedRate(plugin, { check(null) }, 10L, seconds, TimeUnit.SECONDS)
    }

    fun stop() {
        task?.cancel()
        task = null
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        saveState()
        if (value) {
            start()
        } else {
            stop()
        }
    }

    fun setAutoDownload(value: Boolean) {
        autoDownload = value
        saveState()
    }

    fun check(requester: CommandSender?) {
        val request = HttpRequest.newBuilder(URI.create("https://api.modrinth.com/v2/project/$PROJECT/version"))
            .header("Accept", "application/json")
            .header("User-Agent", "DialogsPlus-UpdateChecker/${plugin.pluginMeta.version}")
            .timeout(Duration.ofSeconds(15))
            .GET()
            .build()
        http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .whenComplete { response, error -> handle(requester, response, error) }
    }

    fun download(requester: CommandSender?) {
        val release = latestRelease
        val version = latestVersion
        if (release == null || version == null) {
            requester?.sendMessage(config.format("&cNo update is known yet. Run &f/dialogsplus notifier check&c first."))
            return
        }
        if (stagedVersion == version) {
            requester?.sendMessage(config.format("&7Dialogs+ $version is already downloaded. Restart the server to install it."))
            return
        }
        val url = release.fileUrl
        val hash = release.sha512
        if (url == null || hash == null || !isTrusted(url) || !jarFile.name.endsWith(".jar")) {
            plugin.logger.warning("Auto-update refused: download source could not be verified")
            requester?.sendMessage(config.format("&cThe update could not be verified, so it was not downloaded."))
            return
        }
        if (downloading) {
            requester?.sendMessage(config.format("&7A download is already in progress."))
            return
        }
        downloading = true
        val request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "DialogsPlus-UpdateChecker/${plugin.pluginMeta.version}")
            .timeout(Duration.ofMinutes(2))
            .GET()
            .build()
        requester?.sendMessage(config.format("&7Downloading Dialogs+ $version..."))
        http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())
            .whenComplete { response, error -> stage(requester, version, hash, response, error) }
    }

    fun status(sender: CommandSender) {
        val current = plugin.pluginMeta.version
        sender.sendMessage(config.format("&7Notifier: " + if (enabled) "&aon" else "&coff"))
        sender.sendMessage(config.format("&7Auto-download: " + if (autoDownload) "&aon" else "&coff"))
        sender.sendMessage(config.format("&7Source: &fmodrinth.com/plugin/$PROJECT"))
        sender.sendMessage(config.format("&7Installed: &f$current"))
        val latest = latestVersion
        if (latest == null) {
            sender.sendMessage(config.format("&7Latest: &fno newer version known"))
        } else if (stagedVersion == latest) {
            sender.sendMessage(config.format("&7Latest: &a$latest &7(downloaded, restart to install)"))
        } else {
            sender.sendMessage(config.format("&7Latest: &a$latest &7(update available)"))
        }
    }

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        if (!enabled || !config.updateNotifyOnJoin) {
            return
        }
        val latest = latestVersion ?: return
        val url = latestUrl ?: return
        val player = event.player
        if (!player.hasPermission(PERMISSION)) {
            return
        }
        val message = if (stagedVersion == latest) {
            stagedMessage(latest)
        } else {
            updateMessage(latest, plugin.pluginMeta.version, url)
        }
        player.scheduler.runDelayed(plugin, { _ -> player.sendMessage(message) }, null, 60L)
    }

    private fun handle(requester: CommandSender?, response: HttpResponse<String>?, error: Throwable?) {
        if (error != null || response == null) {
            plugin.logger.warning("Update check failed: ${error?.message}")
            requester?.sendMessage(config.format("&cUpdate check failed. See the console for details."))
            return
        }
        if (response.statusCode() == 404) {
            requester?.sendMessage(config.format("&cThe Modrinth project could not be found."))
            return
        }
        if (response.statusCode() != 200) {
            plugin.logger.warning("Update check failed: HTTP ${response.statusCode()}")
            requester?.sendMessage(config.format("&cUpdate check failed (HTTP ${response.statusCode()})."))
            return
        }

        val release = try {
            findRelease(response.body())
        } catch (e: Exception) {
            plugin.logger.warning("Update check failed: unexpected response from Modrinth")
            requester?.sendMessage(config.format("&cUpdate check failed: unexpected response."))
            return
        }

        if (release == null) {
            requester?.sendMessage(config.format("&cNo release versions found on Modrinth yet."))
            return
        }

        val cleaned = release.number.trim().removePrefix("v").removePrefix("V")
        val current = plugin.pluginMeta.version
        val url = "https://modrinth.com/plugin/$PROJECT/version/" +
                URLEncoder.encode(release.number, StandardCharsets.UTF_8).replace("+", "%20")

        if (!isNewer(cleaned, current)) {
            latestVersion = null
            latestUrl = null
            latestRelease = null
            requester?.sendMessage(config.format("&aDialogs+ is up to date &7($current)&a."))
            return
        }

        latestVersion = cleaned
        latestUrl = url
        latestRelease = release
        val message = updateMessage(cleaned, current, url)
        requester?.sendMessage(message)

        if (requester == null && enabled && announced != cleaned) {
            announced = cleaned
            plugin.logger.info("A new version of Dialogs+ is available: $cleaned (installed $current) $url")
            notifyAdmins(message)
        }

        if (enabled && autoDownload) {
            download(requester)
        }
    }

    private fun stage(
        requester: CommandSender?,
        version: String,
        expectedHash: String,
        response: HttpResponse<ByteArray>?,
        error: Throwable?
    ) {
        try {
            if (error != null || response == null || response.statusCode() != 200) {
                val reason = error?.message ?: "HTTP ${response?.statusCode()}"
                plugin.logger.warning("Auto-update download failed: $reason")
                tell(requester, config.format("&cDownloading Dialogs+ $version failed. See the console for details."))
                return
            }

            val bytes = response.body()
            val digest = MessageDigest.getInstance("SHA-512").digest(bytes)
            val actual = digest.joinToString("") { "%02x".format(it) }
            if (!actual.equals(expectedHash, ignoreCase = true)) {
                plugin.logger.warning("Auto-update discarded: the downloaded file did not match Modrinth's checksum")
                tell(requester, config.format("&cThe downloaded file failed verification and was discarded."))
                return
            }

            val updateFolder = plugin.server.updateFolderFile
            if (!updateFolder.exists()) {
                updateFolder.mkdirs()
            }
            if (!plugin.dataFolder.exists()) {
                plugin.dataFolder.mkdirs()
            }
            val temp = File(plugin.dataFolder, "download.tmp")
            Files.write(temp.toPath(), bytes)
            Files.move(temp.toPath(), File(updateFolder, jarFile.name).toPath(), StandardCopyOption.REPLACE_EXISTING)

            stagedVersion = version
            plugin.logger.info("Dialogs+ $version was downloaded to the update folder and will install on the next restart")
            tell(requester, stagedMessage(version))
        } catch (e: IOException) {
            plugin.logger.warning("Auto-update could not save the file: ${e.message}")
            tell(requester, config.format("&cCould not save the update: ${e.message}"))
        } catch (e: Exception) {
            plugin.logger.warning("Auto-update failed: ${e.message}")
            tell(requester, config.format("&cAuto-update failed. See the console for details."))
        } finally {
            downloading = false
        }
    }

    private fun findRelease(body: String): Release? {
        val versions = JsonParser.parseString(body).asJsonArray
        for (element in versions) {
            val version = element.asJsonObject
            if (version.get("version_type")?.asString != "release") {
                continue
            }
            val number = version.get("version_number")?.asString ?: continue
            var url: String? = null
            var hash: String? = null
            val files = version.getAsJsonArray("files")
            if (files != null && files.size() > 0) {
                var chosen = files.get(0).asJsonObject
                for (file in files) {
                    val candidate = file.asJsonObject
                    if (candidate.get("primary")?.asBoolean == true) {
                        chosen = candidate
                        break
                    }
                }
                url = chosen.get("url")?.asString
                hash = chosen.getAsJsonObject("hashes")?.get("sha512")?.asString
            }
            return Release(number, url, hash)
        }
        return null
    }

    private fun isTrusted(url: String): Boolean {
        return try {
            val uri = URI.create(url)
            uri.scheme == "https" && uri.host == "cdn.modrinth.com"
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    private fun tell(requester: CommandSender?, message: Component) {
        if (requester != null) {
            requester.sendMessage(message)
            return
        }
        notifyAdmins(message)
    }

    private fun notifyAdmins(message: Component) {
        for (player in plugin.server.onlinePlayers) {
            if (player.hasPermission(PERMISSION)) {
                player.sendMessage(message)
            }
        }
    }

    private fun updateMessage(latest: String, current: String, url: String): Component {
        return config.format("&eA new Dialogs+ version is available: &a$latest &7(installed &c$current&7) ")
            .append(Component.text("[Download]", NamedTextColor.AQUA).clickEvent(ClickEvent.openUrl(url)))
    }

    private fun stagedMessage(version: String): Component {
        return config.format("&aDialogs+ $version was downloaded and will be installed on the next server restart.")
    }

    private fun loadState() {
        if (!stateFile.exists()) {
            return
        }
        val state = YamlConfiguration.loadConfiguration(stateFile)
        enabled = state.getBoolean("enabled", enabled)
        autoDownload = state.getBoolean("auto-download", autoDownload)
    }

    private fun saveState() {
        try {
            if (!plugin.dataFolder.exists()) {
                plugin.dataFolder.mkdirs()
            }
            val state = YamlConfiguration()
            state.set("enabled", enabled)
            state.set("auto-download", autoDownload)
            state.save(stateFile)
        } catch (e: IOException) {
            plugin.logger.warning("Could not save notifier.yml: ${e.message}")
        }
    }

    private fun versionParts(version: String): List<Int> {
        return version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
    }

    private fun isNewer(latest: String, current: String): Boolean {
        val a = versionParts(latest)
        val b = versionParts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) {
                return x > y
            }
        }
        return false
    }

    companion object {
        const val PERMISSION = "dialogsplus.update"
        private const val PROJECT = "dialog"
    }
}