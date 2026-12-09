// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
}
// OneDrive có thể đánh dấu thư mục build ReadOnly và làm Gradle không dọn được.
// Đặt đầu ra sinh tự động trong bộ nhớ đệm cục bộ trên Windows.
val oneDriveRoot = providers.environmentVariable("OneDrive").orNull
val isOneDriveProject = oneDriveRoot != null &&
    rootDir.toPath().normalize().startsWith(file(oneDriveRoot).toPath().normalize())
if (System.getProperty("os.name").startsWith("Windows") && isOneDriveProject) {
    val projectKey = rootProject.name + "-" +
        Integer.toUnsignedString(rootDir.absolutePath.hashCode(), 16)
    val localBuildRoot = File(System.getProperty("user.home"),
        "AppData/Local/HNUE/GradleBuilds/" + projectKey)
    allprojects {
        val modulePath = if (path == ":") "root" else path.removePrefix(":").replace(':', '/')
        layout.buildDirectory.set(File(localBuildRoot, modulePath))
    }
}
