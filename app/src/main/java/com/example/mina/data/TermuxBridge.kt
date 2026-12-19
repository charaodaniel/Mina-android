package com.example.mina.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.serialization.Serializable

@Serializable
enum class DevStack(val label: String, val badge: String) {
    WEB_STATIC("HTML / CSS / JS", "Web"),
    PYTHON("Python", "Python"),
    NODE("Node.js", "Node"),
    WEB_CHAT("Chat Web Local", "Web Chat")
}

@Serializable
data class DevProjectFile(
    val relativePath: String,
    val language: String
)

@Serializable
data class DevProjectRecord(
    val id: String,
    val name: String,
    val slug: String,
    val stack: DevStack,
    val port: Int = 8765,
    val localDirPath: String,
    val termuxDirPath: String,
    val createdAtLabel: String,
    val files: List<DevProjectFile> = emptyList()
)

data class TermuxDispatchResult(
    val termuxInstalled: Boolean,
    val launchedViaService: Boolean,
    val copiedToClipboard: Boolean,
    val commandPreview: String,
    val message: String
)

object TermuxBridge {
    const val TERMUX_PACKAGE = "com.termux"
    const val TERMUX_RUN_SERVICE = "com.termux.app.RunCommandService"
    const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
    const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    const val TERMUX_HOME = "/data/data/com.termux/files/home"
    const val TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash"

    const val ENABLE_EXTERNAL_APPS_CMD =
        "mkdir -p ~/.termux && grep -q 'allow-external-apps' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps = true' >> ~/.termux/termux.properties && termux-reload-settings"

    const val INSTALL_TOOLCHAIN_CMD =
        "pkg update -y && pkg install -y python nodejs git && python3 --version && node -v"

    fun isTermuxInstalled(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                TERMUX_PACKAGE,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        }
        true
    }.getOrDefault(false)

    fun copyToClipboard(context: Context, label: String, text: String): Boolean = runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    }.getOrDefault(false)

    fun openTermuxApp(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openTermuxInstallPage(context: Context): Boolean {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://f-droid.org/packages/com.termux/")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun runCommand(
        context: Context,
        shellCommand: String,
        workdir: String = TERMUX_HOME,
        background: Boolean = false
    ): TermuxDispatchResult {
        val installed = isTermuxInstalled(context)
        val copied = copyToClipboard(context, "Comando Termux (Mina)", shellCommand)
        if (!installed) {
            return TermuxDispatchResult(
                termuxInstalled = false,
                launchedViaService = false,
                copiedToClipboard = copied,
                commandPreview = shellCommand,
                message = "Termux não está instalado neste aparelho. O comando foi copiado para a área de transferência e você ainda pode usar o Servidor Local embutido da Mina!"
            )
        }

        val serviceIntent = Intent(ACTION_RUN_COMMAND).apply {
            component = ComponentName(TERMUX_PACKAGE, TERMUX_RUN_SERVICE)
            putExtra(EXTRA_COMMAND_PATH, TERMUX_BASH)
            putExtra(EXTRA_ARGUMENTS, arrayOf("-lc", shellCommand))
            putExtra(EXTRA_WORKDIR, workdir.ifBlank { TERMUX_HOME })
            putExtra(EXTRA_BACKGROUND, background)
            putExtra(EXTRA_SESSION_ACTION, "0")
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
            TermuxDispatchResult(
                termuxInstalled = true,
                launchedViaService = true,
                copiedToClipboard = copied,
                commandPreview = shellCommand,
                message = "Comando enviado para o Termux com sucesso! ♡"
            )
        } catch (_: SecurityException) {
            openTermuxApp(context)
            TermuxDispatchResult(
                termuxInstalled = true,
                launchedViaService = false,
                copiedToClipboard = copied,
                commandPreview = shellCommand,
                message = "Comando copiado e Termux aberto! Se aparecer bloqueio, rode 'allow-external-apps = true' no Termux."
            )
        } catch (e: Exception) {
            openTermuxApp(context)
            TermuxDispatchResult(
                termuxInstalled = true,
                launchedViaService = false,
                copiedToClipboard = copied,
                commandPreview = shellCommand,
                message = "Termux aberto com o comando copiado (cole para executar): ${e.localizedMessage.orEmpty()}"
            )
        }
    }

    fun buildSyncProjectCommand(
        project: DevProjectRecord,
        fileContents: Map<String, String>
    ): String {
        val dir = project.termuxDirPath
        return buildString {
            append("mkdir -p \"")
            append(dir)
            append("\" && cd \"")
            append(dir)
            append("\"")
            for ((relPath, content) in fileContents) {
                val parent = relPath.substringBeforeLast('/', "")
                val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                if (parent.isNotBlank()) {
                    append(" && mkdir -p \"")
                    append(parent)
                    append("\"")
                }
                append(" && echo '")
                append(encoded)
                append("' | base64 -d > \"")
                append(relPath)
                append("\"")
            }
            append(" && ls -la")
        }
    }

    fun buildStartServerCommand(project: DevProjectRecord): String {
        val dir = project.termuxDirPath
        val port = project.port
        val runCmd = when (project.stack) {
            DevStack.WEB_STATIC -> "python3 -m http.server $port --bind 0.0.0.0"
            DevStack.PYTHON -> "python3 server.py $port"
            DevStack.NODE -> "node server.js $port"
            DevStack.WEB_CHAT -> "python3 server.py $port"
        }
        return "cd \"$dir\" && (fuser -k $port/tcp 2>/dev/null || true) && LAN_IP=\$(ip -4 route get 1.1.1.1 2>/dev/null | awk '{for(i=1;i<=NF;i++) if(\$i==\"src\") print \$(i+1)}' | head -n1) && echo \"🚀 Aparelho: http://127.0.0.1:$port\" && ([ -n \"\$LAN_IP\" ] && echo \"🌐 Mesma rede (Wi-Fi): http://\$LAN_IP:$port\" || true) && $runCmd"
    }

    fun buildStopServerCommand(port: Int): String =
        "pkill -f 'http.server $port|server.py $port|server.js $port' 2>/dev/null || echo 'Servidor encerrado'"
}
