package com.propdf.editor.domain

/**
 * Logical feature kits so Annotator (free) and Editor/OCR/Converter (pro / on-demand dynamic modules)
 * stay cleanly decoupled.
 */
enum class PdfKit {
    ANNOTATOR,
    EDITOR,
    OCR,
    CONVERTER,
    SECURITY
}

/**
 * Central feature gate for kit availability (ready to wire to Play Billing / SplitInstallManager).
 */
object PdfFeatureGate {
    var isEditorKitUnlocked: Boolean = true
    var isOcrKitInstalled: Boolean = true
    var isConverterKitInstalled: Boolean = true
    var isSecurityKitUnlocked: Boolean = true

    fun isKitAvailable(kit: PdfKit): Boolean = when (kit) {
        PdfKit.ANNOTATOR -> true
        PdfKit.EDITOR -> isEditorKitUnlocked
        PdfKit.OCR -> isOcrKitInstalled
        PdfKit.CONVERTER -> isConverterKitInstalled
        PdfKit.SECURITY -> isSecurityKitUnlocked
    }
}
