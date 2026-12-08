package com.propdf.editor

import android.app.Application
import com.propdf.editor.data.FileRepository
import com.propdf.editor.data.SettingsStore
import com.propdf.editor.data.db.AppDatabase
import com.propdf.editor.domain.ConverterEngine
import com.propdf.editor.domain.OcrEngine
import com.propdf.editor.domain.PdfEngine
import com.propdf.editor.domain.SecurityEngine
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class ProPdfApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        container = AppContainer(this)
    }
}

class AppContainer(app: Application) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(app) }
    val settingsStore: SettingsStore by lazy { SettingsStore(app) }
    val fileRepository: FileRepository by lazy { FileRepository(app, database.appDao()) }
    val pdfEngine: PdfEngine by lazy { PdfEngine(app) }
    val securityEngine: SecurityEngine by lazy { SecurityEngine() }
    val ocrEngine: OcrEngine by lazy { OcrEngine(app, settingsStore) }
    val converterEngine: ConverterEngine by lazy { ConverterEngine(app, settingsStore) }
}
