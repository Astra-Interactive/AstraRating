plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    alias(libs.plugins.klibs.gradle.java.version)
    alias(libs.plugins.klibs.rules.gradle.linter)
}

dependencies {
    compileOnly(libs.minecraft.itemsadder)
    compileOnly(libs.minecraft.paper.api)

    implementation(libs.klibs.kstorage)
    implementation(libs.klibs.mikro.core)
    implementation(libs.kotlin.coroutines.core)
    implementation(libs.minecraft.astralibs.command)
    implementation(libs.minecraft.astralibs.bukkit.command)
    implementation(libs.minecraft.astralibs.core)
    implementation(libs.minecraft.astralibs.bukkit.core)
    implementation(libs.minecraft.astralibs.menu.bukkit)
    implementation(libs.minecraft.astralibs.skin.bukkit)

    implementation(projects.modules.core.api)
    implementation(projects.modules.gui.api)
    implementation(projects.modules.data.dao)

    testImplementation(libs.tests.kotlin.test)
}

linter {
    unit(ru.astrainteractive.klibs.rules.core.unit.model.UnitRole.Platform())
    rootPackage.set("ru.astrainteractive.astrarating.gui.bukkit")
    extensionKinds.add("slot")
}
