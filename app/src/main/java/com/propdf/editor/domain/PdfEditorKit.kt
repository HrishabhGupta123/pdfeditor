package com.propdf.editor.domain

/**
 * Modular Editor Kit (Pro / On-Demand Ready):
 * Encapsulates direct PDF content-stream editing capabilities (Edit Text, Edit Objects, Edit Tables),
 * cleanly separated from [PdfAnnotationKit] so Editor tools can be gated or split into a dynamic feature module.
 */
class PdfEditorKit {
    fun isAvailable(): Boolean = PdfFeatureGate.isKitAvailable(PdfKit.EDITOR)
}
