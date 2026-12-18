//! Shared helpers for Ghostscript integration tests.

#![allow(dead_code)]

use std::path::Path;

fn assemble_pdf(path: &Path, objects: &[String]) {
    assemble_pdf_with_trailer(path, objects, "");
}

fn assemble_pdf_with_trailer(path: &Path, objects: &[String], trailer_extra: &str) {
    let mut pdf = String::from("%PDF-1.4\n");
    let mut offsets = Vec::with_capacity(objects.len());

    for (index, body) in objects.iter().enumerate() {
        offsets.push(pdf.len());
        pdf.push_str(&format!("{} 0 obj\n{}\nendobj\n", index + 1, body));
    }

    let xref_offset = pdf.len();
    pdf.push_str(&format!("xref\n0 {}\n", objects.len() + 1));
    pdf.push_str("0000000000 65535 f \n");
    for offset in &offsets {
        pdf.push_str(&format!("{:010} 00000 n \n", offset));
    }
    pdf.push_str(&format!(
        "trailer\n<< /Size {} /Root 1 0 R {} >>\nstartxref\n{}\n%%EOF\n",
        objects.len() + 1,
        trailer_extra,
        xref_offset
    ));

    std::fs::write(path, pdf.as_bytes()).expect("failed to write PDF");
}

/// Generate a minimal valid PDF with one blank page.
pub fn create_minimal_pdf(path: &Path) {
    let objects = vec![
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>".to_string(),
    ];
    assemble_pdf(path, &objects);
}

/// Generate a minimal PDF with document info metadata.
pub fn create_pdf_with_info(path: &Path) {
    let objects = vec![
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>".to_string(),
        "<< /Title (Test Document) /Author (Alice) /Subject (Testing) \
         /Creator (JUnit) /Producer (PdfAConverter Tests) \
         /CreationDate (D:20260101000000Z) >>"
            .to_string(),
    ];
    assemble_pdf_with_trailer(path, &objects, "/Info 4 0 R");
}

/// Generate a PDF with XMP document metadata referenced from the catalog.
pub fn create_pdf_with_metadata(path: &Path) {
    let xmp = "\
<?xpacket begin='' id='W5M0MpCehiHzreSzNTczkc9d'?>
<x:xmpmeta xmlns:x='adobe:ns:meta/'>
  <rdf:RDF xmlns:rdf='http://www.w3.org/1999/02/22-rdf-syntax-ns#'>
    <rdf:Description rdf:about=''
      xmlns:dc='http://purl.org/dc/elements/1.1/'>
      <dc:title>Test Document</dc:title>
      <dc:creator>Alice</dc:creator>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
<?xpacket end='w'?>";

    let objects = vec![
        "<< /Type /Catalog /Pages 2 0 R /Metadata 4 0 R >>".to_string(),
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>".to_string(),
        format!(
            "<< /Type /Metadata /Subtype /XML /Length {} >>\nstream\n{}\nendstream",
            xmp.len(),
            xmp
        ),
    ];
    assemble_pdf(path, &objects);
}

/// Generate a multi-page PDF.
pub fn create_multi_page_pdf(path: &Path, page_count: usize) {
    let kids: Vec<String> = (0..page_count).map(|i| format!("{} 0 R", 3 + i)).collect();
    let mut objects = vec![
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        format!("<< /Type /Pages /Kids [{}] /Count {} >>", kids.join(" "), page_count),
    ];
    for _ in 0..page_count {
        objects.push("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>".to_string());
    }
    assemble_pdf(path, &objects);
}

/// Check if Ghostscript is available.
pub fn gs_available() -> bool {
    std::process::Command::new("gs")
        .arg("--version")
        .output()
        .map(|o| o.status.success())
        .unwrap_or(false)
}

/// Get the test output directory.
pub fn test_dir() -> std::path::PathBuf {
    std::env::temp_dir().join("pdfa_test_ghostscript")
}

/// Create the test directory and return its path.
pub fn ensure_test_dir() -> std::path::PathBuf {
    let dir = test_dir();
    std::fs::create_dir_all(&dir).ok();
    dir
}
