package com.amtel.autorecharge.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the notification small-icon contract that OEM status bars rely on:
 * monochrome white silhouettes on transparent backgrounds, with no density/API variants
 * that could make Android pick a different asset on another Samsung/One UI version.
 */
class NotificationIconResourcesTest {

    private val resDir: File =
        listOf(File("src/main/res"), File("app/src/main/res")).firstOrNull { it.isDirectory }
            ?: error("Could not locate Android resources from ${File(".").absolutePath}")

    private fun notificationIcons(): List<File> =
        File(resDir, "drawable").listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith("ic_notification_") && it.extension == "xml" }

    @Test
    fun `notification icons are white silhouettes on transparent backgrounds`() {
        val icons = notificationIcons()
        assertTrue("Expected notification icon drawables", icons.isNotEmpty())
        for (icon in icons) {
            val xml = icon.readText()
            val fills = Regex("""android:fillColor="([^"]+)"""")
                .findAll(xml)
                .map { it.groupValues[1] }
                .toList()
            assertTrue("${icon.name} has no fill", fills.isNotEmpty())
            fills.forEach { color ->
                assertEquals(
                    "${icon.name} must use a monochrome white fill",
                    "#FFFFFFFF",
                    color.uppercase()
                )
            }
            assertFalse("${icon.name} must not embed a background shape", xml.contains("<shape"))
            assertFalse("${icon.name} must not use a solid background", xml.contains("<solid"))
            assertFalse("${icon.name} must not set a background", xml.contains("android:background"))
            assertFalse("${icon.name} must not use a gradient", xml.contains("<gradient"))
        }
    }

    @Test
    fun `notification icons have no density or API qualified variants`() {
        val variants = resDir.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("drawable") && it.name != "drawable" }
            .flatMap { dir ->
                dir.listFiles().orEmpty().filter { it.name.startsWith("ic_notification_") }
            }

        assertTrue(
            "Unexpected qualified notification icons: ${variants.map { it.path }}",
            variants.isEmpty()
        )
    }

    @Test
    fun `notification icons are not reused launcher or mipmap assets`() {
        val names = notificationIcons().map { it.nameWithoutExtension }
        assertTrue(names.isNotEmpty())
        assertFalse("ic_launcher must stay a launcher icon", "ic_launcher" in names)
        val mipmapIcons = resDir.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("mipmap") }
            .flatMap { dir ->
                dir.listFiles().orEmpty().filter { it.name.startsWith("ic_notification_") }
            }

        assertTrue("Notification icons must not live in mipmap folders", mipmapIcons.isEmpty())
    }
}
