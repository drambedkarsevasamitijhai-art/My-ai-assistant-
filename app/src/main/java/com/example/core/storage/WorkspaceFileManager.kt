package com.example.core.storage

import android.content.Context
import java.io.File

class WorkspaceFileManager(private val context: Context) {

    val workspaceRoot: File
        get() = File(context.filesDir, "workspaces/default_project").apply {
            if (!exists()) mkdirs()
        }

    val snapshotsRoot: File
        get() = File(context.filesDir, "workspaces/.snapshots").apply {
            if (!exists()) mkdirs()
        }

    fun ensureStarterProjectIfEmpty() {
        val existing = workspaceRoot.listFiles()
        if (existing.isNullOrEmpty()) {
            File(workspaceRoot, "index.html").writeText(
                """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>AI Infinity Neural Node</title>
                  <link rel="stylesheet" href="styles.css" />
                </head>
                <body>
                  <main class="hud">
                    <span class="badge">AI CORE // ONLINE</span>
                    <h1>AI INFINITY</h1>
                    <p>Holographic Web Node running inside Code Studio Live Preview.</p>
                    <button id="pulseBtn">Run Diagnostic Pulse</button>
                    <div id="output" class="output">Ready.</div>
                  </main>
                  <script src="app.js"></script>
                </body>
                </html>
                """.trimIndent()
            )
            File(workspaceRoot, "styles.css").writeText(
                """
                body {
                  margin: 0;
                  min-height: 100vh;
                  display: grid;
                  place-items: center;
                  background: radial-gradient(circle at top, #121830, #03050A);
                  color: #EAF4FF;
                  font-family: system-ui, sans-serif;
                }
                .hud {
                  padding: 24px;
                  border-radius: 18px;
                  border: 1px solid rgba(0, 217, 255, 0.4);
                  background: rgba(16, 24, 39, 0.85);
                  max-width: 340px;
                  text-align: center;
                }
                .badge {
                  font-size: 11px;
                  letter-spacing: 1.5px;
                  color: #00D9FF;
                }
                h1 {
                  margin: 10px 0 6px;
                  color: #B66CFF;
                }
                button {
                  margin-top: 14px;
                  padding: 10px 18px;
                  border: 0;
                  border-radius: 10px;
                  background: linear-gradient(90deg, #8B5CF6, #00D9FF);
                  color: #03050A;
                  font-weight: 700;
                }
                .output {
                  margin-top: 12px;
                  font-size: 13px;
                  color: #FFB84D;
                }
                """.trimIndent()
            )
            File(workspaceRoot, "app.js").writeText(
                """
                const btn = document.getElementById('pulseBtn');
                const out = document.getElementById('output');
                let count = 0;
                btn?.addEventListener('click', () => {
                  count += 1;
                  out.textContent = 'Neural Pulse #' + count + ' verified at ' + new Date().toLocaleTimeString();
                });
                """.trimIndent()
            )
            File(workspaceRoot, "MainModule.kt").writeText(
                """
                package com.aistudio.generated

                data class NeuralNode(
                    val id: String,
                    val status: String,
                    val confidence: Double
                )

                fun summarizeNodes(nodes: List<NeuralNode>): String {
                    val active = nodes.count { it.status == "ACTIVE" }
                    return "Active nodes: ${'$'}active / ${'$'}{nodes.size}"
                }
                """.trimIndent()
            )
            File(workspaceRoot, "README.md").writeText(
                """
                # AI Infinity Workspace
                Local sandboxed project workspace stored securely in app-private storage.
                Edit HTML/CSS/JS and tap Live Preview, or inspect Kotlin & JSON files.
                """.trimIndent()
            )
        }
    }

    fun listFiles(dir: File = workspaceRoot): List<File> {
        ensureStarterProjectIfEmpty()
        return dir.listFiles()
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()
    }

    fun readFile(file: File): String = runCatching { file.readText() }.getOrElse { "" }

    fun writeFile(relativePath: String, content: String): File {
        val target = safeResolve(relativePath)
        target.parentFile?.mkdirs()
        target.writeText(content)
        return target
    }

    fun createFolder(relativePath: String): Boolean {
        val target = safeResolve(relativePath)
        return target.mkdirs()
    }

    fun renameFile(file: File, newName: String): File? {
        val cleanName = newName.trim().replace("/", "_")
        if (cleanName.isBlank()) return null
        val dest = File(file.parentFile ?: workspaceRoot, cleanName)
        return if (file.renameTo(dest)) dest else null
    }

    fun deleteFile(file: File): Boolean {
        if (file == workspaceRoot) return false
        return if (file.isDirectory) file.deleteRecursively() else file.delete()
    }

    fun copyFile(file: File, newName: String): File? {
        if (!file.exists() || file.isDirectory) return null
        val dest = File(file.parentFile ?: workspaceRoot, newName.trim())
        return runCatching { file.copyTo(dest, overwrite = true) }.getOrNull()
    }

    fun safeResolve(relativePath: String): File {
        val clean = relativePath.trimStart('/').replace("..", "")
        return File(workspaceRoot, clean)
    }

    fun listSnapshots(): List<File> {
        return snapshotsRoot.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun createCommitSnapshot(message: String, branch: String): File {
        val stamp = System.currentTimeMillis()
        val safeMsg = message.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "snapshot" }
        val snapDir = File(snapshotsRoot, "${stamp}_${branch}_$safeMsg").apply { mkdirs() }
        workspaceRoot.walkTopDown().filter { it.isFile }.forEach { src ->
            val rel = src.relativeTo(workspaceRoot).path
            val dst = File(snapDir, rel)
            dst.parentFile?.mkdirs()
            src.copyTo(dst, overwrite = true)
        }
        File(snapDir, ".commit_meta").writeText("branch=$branch\nmessage=$message\ntimestamp=$stamp")
        return snapDir
    }
}
