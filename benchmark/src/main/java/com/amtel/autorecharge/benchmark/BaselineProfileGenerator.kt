package com.amtel.autorecharge.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() = baselineProfileRule.collect(
        packageName = "com.amtel.autorecharge",
        maxIterations = 5,
        stableIterations = 2
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text("Dashboard")), 5_000)
        device.findObject(By.text("Transactions")).click()
        device.wait(Until.hasObject(By.text("Transactions")), 5_000)
        device.findObject(By.text("Automation")).click()
        device.wait(Until.hasObject(By.text("Automation")), 5_000)
        device.findObject(By.text("Settings")).click()
        device.wait(Until.hasObject(By.text("Settings")), 5_000)
        device.findObject(By.text("Dashboard")).click()
        device.wait(Until.hasObject(By.text("casri data amtel")), 5_000)
    }
}
