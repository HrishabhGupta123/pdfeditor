# ProPDF Companion Backend (Optional)

By default, **ProPDF Editor** runs 100% on-device. If you want high-fidelity layout-preserving `PDF -> DOCX` conversions or server-side text/OCR processing:

```bash
cd backend
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

Then in the Android app's **Settings**, enable **Use Companion Backend** and set the URL (e.g. `http://10.0.2.2:8000` for Android Emulator, or your PC's LAN IP for a physical device).
