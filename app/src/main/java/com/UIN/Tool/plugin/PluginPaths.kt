package com.UIN.Tool.plugin

import com.UIN.Tool.UinApplication
import com.UIN.Tool.constants.AppConstants as Constants
import com.UIN.Tool.log.Logger
import java.io.File

/**
 * 7.1.0 / P0-3：插件「共享工作目录」与「私有镜像」两份路径的唯一入口。
 *
 * 共享目录仍然是 [Constants.PLUGIN_DIR]/<pluginId>，后端脚本、`.incoming/`、
 * 归档/解压产物和用户数据都留在那里 —— 实体 Termux 与内置 proot 都从这里
 * 启动，proot 的挂载点也指向它，老插件因此零改动。
 *
 * 应用私有目录（`filesDir/plugin_bundles/<pluginId>`）只放**宿主会加载/执行的
 * 入口文件**：plugin.json、plugin.dex、icon.png、web/、lib/、res/、assets/。
 * WebView 从镜像加载，DexClassLoader 从镜像加载，插件列表读镜像里的清单。
 * 其它应用（哪怕有「所有文件访问」）改写共享目录里的 web/dex 不会再影响宿主。
 *
 * 镜像缺失时回退到共享目录：首次升级从旧版本迁移、或旧备份恢复后还没来得及
 * 重建镜像时，插件仍然可用。安装/迁移/恢复完成后 [mirrorFromShared] 会补上。
 */
object PluginPaths {

    private const val TAG = "PluginPaths"
    const val PRIVATE_ROOT_NAME = "plugin_bundles"

    /** 宿主入口文件（顶层）。 */
    private val BUNDLE_TOP_FILES = listOf(
        "plugin.json",
        "plugin.dex",
        "icon.png",
        "README.md"
    )

    /** 宿主入口目录。 */
    private val BUNDLE_TOP_DIRS = listOf(
        "web",
        "lib",
        "res",
        "assets"
    )

    /** 共享工作目录：脚本、数据、投递文件都在这里。 */
    fun sharedDir(pluginId: String): File = File(Constants.PLUGIN_DIR, pluginId)

    /** 私有镜像根目录；拿不到 Application 时返回 null。 */
    private fun privateRoot(): File? {
        val context = try {
            UinApplication.getAppContext()
        } catch (e: Throwable) {
            Logger.w(TAG, "application context unavailable, fall back to shared plugin dir")
            return null
        }
        return File(context.filesDir, PRIVATE_ROOT_NAME)
    }

    /** 精确的私有镜像目录（不判断是否存在）。 */
    fun bundleDirExact(pluginId: String): File? = privateRoot()?.let { File(it, pluginId) }

    fun hasBundle(pluginId: String): Boolean =
        bundleDirExact(pluginId)?.let { File(it, Constants.PLUGIN_CONFIG_FILE).isFile } == true

    /**
     * 宿主加载入口文件时使用的目录：优先私有镜像，镜像不存在时回退共享目录。
     * 注意：不要用它判断「插件是否已安装」，安装状态见 PluginManager 的登记表。
     */
    fun bundleDir(pluginId: String): File {
        val exact = bundleDirExact(pluginId)
        return if (exact != null && File(exact, Constants.PLUGIN_CONFIG_FILE).isFile) {
            exact
        } else {
            sharedDir(pluginId)
        }
    }

    /** 宿主清单文件（权威副本）。 */
    fun manifestFile(pluginId: String): File =
        File(bundleDir(pluginId), Constants.PLUGIN_CONFIG_FILE)

    fun dexFile(pluginId: String): File =
        File(bundleDir(pluginId), Constants.PLUGIN_DEX_FILE)

    fun iconFile(pluginId: String, iconName: String): File =
        File(bundleDir(pluginId), iconName.ifEmpty { "icon.png" })

    fun entryFile(pluginId: String, entry: String): File =
        File(bundleDir(pluginId), entry)

    /**
     * 把共享目录里的入口文件复制成私有镜像。先写 staging 目录再整体替换，
     * 中途失败不会留下半份镜像。返回 false 时调用方应视为安装/迁移失败。
     */
    fun mirrorFromShared(pluginId: String, sourceDir: File = sharedDir(pluginId)): Boolean {
        val update = publishBundle(pluginId, sourceDir) ?: return false
        update.commit()
        return true
    }

    /** 调用方在共享目录、登记表都发布完成后提交；失败时恢复原私有副本。 */
    internal class BundleUpdate(private val target: File, private val backup: File?) {
        private var finalized = false

        fun commit() {
            if (finalized) return
            finalized = true
            backup?.let { deleteRecursively(it) }
        }

        fun rollback(): Boolean {
            if (finalized) return false
            val failed = File(target.parentFile, ".${target.name}.failed_${java.util.UUID.randomUUID()}")
            if (target.exists() && !target.renameTo(failed)) {
                Logger.e(TAG, "cannot move failed plugin bundle; previous bundle retained at ${backup?.path}")
                return false
            }
            if (backup != null && !backup.renameTo(target)) {
                // 放回失败的新镜像，避免目标路径凭空消失；旧副本仍在 backup 等待恢复。
                if (failed.exists()) failed.renameTo(target)
                Logger.e(TAG, "cannot restore plugin bundle; previous bundle retained at ${backup.path}")
                return false
            }
            deleteRecursively(failed)
            finalized = true
            return true
        }
    }

    internal fun publishBundle(pluginId: String, sourceDir: File): BundleUpdate? {
        if (!sourceDir.isDirectory) {
            Logger.w(TAG, "mirror skipped, source missing: ${sourceDir.absolutePath}")
            return null
        }
        val sourceRoot = try {
            sourceDir.canonicalFile
        } catch (e: Exception) {
            Logger.w(TAG, "cannot resolve plugin source directory: ${sourceDir.path}")
            return null
        }
        val sharedRoot = try {
            File(Constants.PLUGIN_DIR).canonicalFile
        } catch (e: Exception) {
            Logger.w(TAG, "cannot resolve shared plugin directory")
            return null
        }
        if (sourceRoot.parentFile?.path != sharedRoot.path || sourceRoot.name != pluginId) {
            Logger.w(TAG, "refusing plugin bundle source outside its shared directory: ${sourceDir.path}")
            return null
        }
        if (!File(sourceDir, Constants.PLUGIN_CONFIG_FILE).isFile) {
            Logger.w(TAG, "mirror skipped, plugin.json missing: ${sourceDir.absolutePath}")
            return null
        }
        val root = privateRoot() ?: return null
        if (!root.exists() && !root.mkdirs()) {
            Logger.e(TAG, "cannot create private plugin root: ${root.absolutePath}")
            return null
        }

        val token = java.util.UUID.randomUUID().toString()
        val staging = File(root, ".$pluginId.staging_$token")
        val target = File(root, pluginId)
        val backup = File(root, ".$pluginId.old_$token")

        val copied = try {
            if (!staging.mkdirs()) return null
            fun checkedSource(file: File): File {
                val canonical = file.canonicalFile
                if (!canonical.path.startsWith(sourceRoot.path + File.separator)) {
                    throw java.io.IOException("bundle source escapes plugin directory: ${file.path}")
                }
                return file
            }
            BUNDLE_TOP_FILES.forEach { name ->
                val src = checkedSource(File(sourceDir, name))
                if (src.isFile) src.copyTo(File(staging, name), overwrite = true)
            }
            var directoriesCopied = true
            BUNDLE_TOP_DIRS.forEach { name ->
                val src = checkedSource(File(sourceDir, name))
                if (src.isDirectory && !copyDirectory(src, File(staging, name))) {
                    directoriesCopied = false
                }
            }
            directoriesCopied && File(staging, Constants.PLUGIN_CONFIG_FILE).isFile
        } catch (e: Exception) {
            Logger.e(TAG, "mirror failed: $pluginId", e)
            false
        }

        if (!copied) {
            deleteRecursively(staging)
            return null
        }

        // 同文件系统内 rename 是原子的：旧镜像先让位，再换上新的。若旧镜像
        // 无法安全移到备份位置，必须保留它并中止，不能为新镜像腾位置时直接删掉。
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(backup)) {
            Logger.e(TAG, "cannot preserve existing plugin bundle: $pluginId")
            deleteRecursively(staging)
            return null
        }
        if (!staging.renameTo(target)) {
            if (hadTarget && !backup.renameTo(target)) {
                Logger.e(TAG, "mirror swap and rollback failed; previous bundle retained at ${backup.absolutePath}")
            } else {
                Logger.e(TAG, "mirror swap failed: $pluginId")
            }
            deleteRecursively(staging)
            return null
        }
        Logger.i(TAG, "plugin bundle mirrored: $pluginId -> ${target.absolutePath}")
        return BundleUpdate(target, backup.takeIf { hadTarget })
    }

    fun deleteBundle(pluginId: String) {
        bundleDirExact(pluginId)?.let { deleteRecursively(it) }
    }

    /** 递归删除（失败只记日志，不抛）。 */
    private fun deleteRecursively(file: File) {
        try {
            if (file.exists() && !file.deleteRecursively()) {
                Logger.w(TAG, "delete incomplete: ${file.absolutePath}")
            }
        } catch (e: Exception) {
            Logger.w(TAG, "delete failed: ${file.absolutePath}: ${e.message}")
        }
    }

    private fun copyDirectory(src: File, dst: File): Boolean {
        return copyDirectory(src, dst, src.canonicalPath, mutableSetOf(), 0)
    }

    private fun copyDirectory(src: File, dst: File, rootPath: String, active: MutableSet<String>, depth: Int): Boolean {
        val sourcePath = src.canonicalPath
        if (depth > 128 || (sourcePath != rootPath && !sourcePath.startsWith(rootPath + File.separator))) return false
        if (!active.add(sourcePath)) return false
        try {
            if (!dst.exists() && !dst.mkdirs()) return false
            val children = src.listFiles() ?: return false
            return children.all { child ->
                val target = File(dst, child.name)
                if (!child.canonicalPath.startsWith(rootPath + File.separator)) return@all false
                if (child.isDirectory) {
                    copyDirectory(child, target, rootPath, active, depth + 1)
                } else if (child.isFile) {
                    child.copyTo(target, overwrite = true)
                    true
                } else {
                    false
                }
            }
        } finally {
            active.remove(sourcePath)
        }
    }
}
