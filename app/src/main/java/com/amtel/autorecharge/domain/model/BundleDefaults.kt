package com.amtel.autorecharge.domain.model

object BundleDefaults {
    val all: List<BundleOption> = listOf(
        BundleOption(0.25, "10h Unl", PlanType.BULAAL),
        BundleOption(0.5, "36h Unl", PlanType.BULAAL),
        BundleOption(1.0, "3d Unl", PlanType.BULAAL),
        BundleOption(2.5, "Weekly Unl", PlanType.BULAAL),
        BundleOption(5.5, "15d Unl", PlanType.BULAAL),
        BundleOption(10.0, "Monthly Unl", PlanType.BULAAL),

        BundleOption(0.1, "700MB", PlanType.BULAAL_LITE),
        BundleOption(0.25, "10h Unl", PlanType.BULAAL_LITE),
        BundleOption(0.5, "60h Unl", PlanType.BULAAL_LITE),
        BundleOption(2.0, "Weekly Unl", PlanType.BULAAL_LITE),

        BundleOption(0.1, "500MB", PlanType.TANAAD_ZONE_1),
        BundleOption(0.25, "1GB", PlanType.TANAAD_ZONE_1),
        BundleOption(0.5, "2GB", PlanType.TANAAD_ZONE_1),
        BundleOption(1.0, "4GB", PlanType.TANAAD_ZONE_1),
        BundleOption(3.0, "10GB", PlanType.TANAAD_ZONE_1),
        BundleOption(5.0, "25GB", PlanType.TANAAD_ZONE_1),
        BundleOption(8.0, "51GB", PlanType.TANAAD_ZONE_1),

        BundleOption(0.1, "700MB", PlanType.TANAAD_ZONE_2),
        BundleOption(0.25, "1.5GB", PlanType.TANAAD_ZONE_2),
        BundleOption(0.5, "3GB", PlanType.TANAAD_ZONE_2),
        BundleOption(1.0, "10GB", PlanType.TANAAD_ZONE_2),
        BundleOption(3.0, "20GB", PlanType.TANAAD_ZONE_2),
        BundleOption(5.0, "45GB", PlanType.TANAAD_ZONE_2),
        BundleOption(8.0, "80GB", PlanType.TANAAD_ZONE_2)
    )

    fun forPlan(plan: PlanType): List<BundleOption> = all.filter { it.plan == plan }

    fun isValidAmount(plan: PlanType, amount: Double): Boolean {
        return forPlan(plan).any { it.amount == amount }
    }

    /**
     * Bulaal Lite (*919#) does not offer $0.25 or $0.10 bundles. As an exception,
     * those two amounts are purchased through Bulaal Zone 1 (*918#) and
     * Tanaad Zone 2 (*970#) while the customer keeps their Bulaal Lite plan.
     */
    fun effectivePlan(plan: PlanType, amount: Double): PlanType = when {
        plan == PlanType.BULAAL_LITE && amount == 0.25 -> PlanType.BULAAL
        plan == PlanType.BULAAL_LITE && amount == 0.1 -> PlanType.TANAAD_ZONE_2
        else -> plan
    }
}
