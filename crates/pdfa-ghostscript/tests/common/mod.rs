//! Shared helpers for Ghostscript integration tests.

#![allow(dead_code)]

use std::path::Path;

/// Generate a minimal valid PDF with one blank page.
pub fn create_minimal_pdf(path: &Path) {
    let pdf = b"\
%PDF-1.4
1 0 obj
<< /Type /Catalog /Pages 2 0 R >>
endobj
2 0 obj
<< /Type /Pages /Kids [3 0 R] /Count 1 >>
endobj
3 0 obj
<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>
endobj
xref
0 4
0000000000 65535 f 
0000000009 00000 n 
0000000058 00000 n 
0000000115 00000 n 
trailer
<< /Size 4 /Root 1 0 R >>
startxref
190
%%EOF";
    std::fs::write(path, pdf).expect("failed to write minimal PDF");
}

/// Generate a PDF with document info metadata.
pub fn create_pdf_with_metadata(path: &Path) {
    let pdf = b"\
%PDF-1.4
1 0 obj
<< /Type /Catalog /Pages 2 0 R >>
endobj
2 0 obj
<< /Type /Pages /Kids [3 0 R] /Count 1 >>
endobj
3 0 obj
<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>
endobj
4 0 obj
<< /Type /Metadata /Subtype /XML /Length 1000 >>
stream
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
<?xpacket end='w'?>
endstream
endobj
xref
0 5
0000000000 65535 f 
0000000009 00000 n 
0000000058 00000 n 
0000000115 00000 n 
0000000175 00000 n 
trailer
<< /Size 5 /Root 1 0 R >>
startxref
755
%%EOF";
    std::fs::write(path, pdf).expect("failed to write PDF with metadata");
}

/// Generate a multi-page PDF.
pub fn create_multi_page_pdf(path: &Path, page_count: usize) {
    let mut pdf = Vec::new();
    pdf.extend_from_slice(b"%PDF-1.4\n");
    pdf.extend_from_slice(b"1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

    let kids: Vec<String> = (0..page_count).map(|i| format!("{} 0 R", 3 + i)).collect();
    let pages_entry = format!(
        "2 0 obj\n<< /Type /Pages /Kids [{}] /Count {} >>\nendobj\n",
        kids.join(" "),
        page_count
    );
    pdf.extend_from_slice(pages_entry.as_bytes());

    for i in 0..page_count {
        let page = format!(
            "{} 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>\nendobj\n",
            3 + i
        );
        pdf.extend_from_slice(page.as_bytes());
    }

    let xref_offset = pdf.len();
    let obj_count = page_count + 3;
    let mut xref = format!("xref\n0 {}\n0000000000 65535 f \n", obj_count);

    let mut pos = b"%PDF-1.4\n".len();
    let obj1 = b"1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n".len();
    let pages_len = pages_entry.len();

    xref.push_str(&format!("{:010} 00000 n \n", pos));
    pos += obj1;
    xref.push_str(&format!("{:010} 00000 n \n", pos));
    pos += pages_len;
    for _ in 0..page_count {
        let page_len = format!(
            "{} 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>\nendobj\n",
            3 + 1
        )
        .len();
        xref.push_str(&format!("{:010} 00000 n \n", pos));
        pos += page_len;
    }

    xref.push_str(&format!(
        "trailer\n<< /Size {} /Root 1 0 R >>\nstartxref\n{}\n%%EOF\n",
        obj_count, xref_offset
    ));
    pdf.extend_from_slice(xref.as_bytes());
    std::fs::write(path, pdf).expect("failed to write multi-page PDF");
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
