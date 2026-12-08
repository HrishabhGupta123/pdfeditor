import io.BytesIO
import os
import tempfile
from fastapi import FastAPI, File, UploadFile, HTTPException
from fastapi.responses import Response, PlainTextResponse
import fitz  # PyMuPDF
from pdf2docx import Converter

app = FastAPI(title="ProPDF Companion Backend", version="1.0.0")


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/api/convert/pdf-to-docx")
async def pdf_to_docx(file: UploadFile = File(...)):
    data = await file.read()
    with tempfile.NamedTemporaryFile(suffix=".pdf", delete=False) as pdf_tmp:
        pdf_tmp.write(data)
        pdf_path = pdf_tmp.name
    docx_path = pdf_path.replace(".pdf", ".docx")
    try:
        cv = Converter(pdf_path)
        cv.convert(docx_path)
        cv.close()
        with open(docx_path, "rb") as f:
            docx_bytes = f.read()
        return Response(
            content=docx_bytes,
            media_type="application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        )
    except Exception as exc:
        raise HTTPException(status_code=500, detail=str(exc))
    finally:
        for p in (pdf_path, docx_path):
            if os.path.exists(p):
                os.remove(p)


@app.post("/api/ocr")
async def ocr_pdf(file: UploadFile = File(...)):
    data = await file.read()
    try:
        doc = fitz.open(stream=data, filetype="pdf")
        pages_text = []
        for idx, page in enumerate(doc):
            pages_text.append(f"--- Page {idx + 1} ---\n{page.get_text('text')}")
        return PlainTextResponse("\n\n".join(pages_text))
    except Exception as exc:
        raise HTTPException(status_code=500, detail=str(exc))
