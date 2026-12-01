plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.3"

stonecutter parameters {
    replacements {
        string(current.parsed < "26.2") {
            replace("Minecraft.getInstance().gui.toastManager()", "Minecraft.getInstance().getToastManager()")
        }
        string(current.parsed < "26.2") {
            replace("Minecraft.getInstance().gui.screen()", "Minecraft.getInstance().screen")
        }
    }
}
