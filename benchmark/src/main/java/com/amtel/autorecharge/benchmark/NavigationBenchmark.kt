package com.amtel.autorecharge.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkRule
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.measureRepeated
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun bottomNavigationTabs() = benchmarkRule.measureRepeated(
        packageName = "com.amtel.autorecharge",
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            startActivityAndWait()
            device.wait(Until.hasObject(By.text("Dashboard")), 5_000)
        }
    ) {
        device.findObject(By.text("Transactions")).click()
        device.wait(Until.hasObject(By.text("Transactions")), 5_000)
        device.findObject(By.text("Customers")).click()
        device.wait(Until.hasObject(By.text("Customers")), 5_000)
        device.findObject(By.text("Settings")).click()
        device.wait(Until.hasObject(By.text("Settings")), 5_000)
        device.findObject(By.text("Dashboard")).click()
        device.wait(Until.hasObject(By.text("casri data amtel")), 5_000)
    }

    @Test
    fun dashboardToTransactionHistory() = benchmarkRule.measureRepeated(
        packageName = "com.amtel.autorecharge",
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = { startActivityAndWait() }
    ) {
        device.findObject(By.text("Transactions")).click()
        device.wait(Until.hasObject(By.text("Transactions")), 5_000)
        device.findObject(By.text("Dashboard")).click()
        device.wait(Until.hasObject(By.text("casri data amtel")), 5_000)
    }
}
