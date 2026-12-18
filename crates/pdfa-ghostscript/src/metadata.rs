//! PDF metadata and PDF/A level extraction.

use std::path::Path;

use lopdf::{Dictionary, Document, Object};
use pdfa_core::{
    error::{PdfAError, Result},
    types::{PdfALevel, PdfInfo},
};

/// Read PDF information and metadata using a lightweight PDF parser.
pub fn read_info(path: &Path) -> Result<PdfInfo> {
    let bytes = std::fs::read(path)?;
    let doc = Document::load_mem(&bytes)
        .map_err(|e| PdfAError::InvalidPdf(format!("{}: {e}", path.display())))?;

    let info_dict = info_dictionary(&doc);
    let xmp = extract_xmp(&doc);

    let title = dict_text(&doc, info_dict, b"Title")
        .or_else(|| xmp.as_deref().and_then(|xml| xmp_value(xml, "dc:title")));
    let author = dict_text(&doc, info_dict, b"Author")
        .or_else(|| xmp.as_deref().and_then(|xml| xmp_value(xml, "dc:creator")));
    let subject = dict_text(&doc, info_dict, b"Subject")
        .or_else(|| xmp.as_deref().and_then(|xml| xmp_value(xml, "dc:description")));
    let creator = dict_text(&doc, info_dict, b"Creator");
    let producer = dict_text(&doc, info_dict, b"Producer");
    let creation_date = dict_text(&doc, info_dict, b"CreationDate");

    let pdf_a_level = xmp
        .as_deref()
        .and_then(detect_pdf_a_level)
        .or_else(|| detect_pdf_a_level(&String::from_utf8_lossy(&bytes)));

    Ok(PdfInfo {
        title,
        author,
        subject,
        creator,
        producer,
        creation_date,
        pages: Some(doc.get_pages().len()),
        is_encrypted: Some(doc.is_encrypted()),
        pdf_a_level,
    })
}

fn info_dictionary(doc: &Document) -> Option<&Dictionary> {
    let object = doc.trailer.get(b"Info").ok()?;
    match doc.dereference(object).ok()?.1 {
        Object::Dictionary(dict) => Some(dict),
        _ => None,
    }
}

fn dict_text(doc: &Document, dict: Option<&Dictionary>, key: &[u8]) -> Option<String> {
    let object = dict?.get_deref(key, doc).ok()?;
    match object {
        Object::String(bytes, _) => {
            let text = decode_pdf_text(bytes);
            if text.is_empty() {
                None
            } else {
                Some(text)
            }
        }
        _ => None,
    }
}

fn decode_pdf_text(bytes: &[u8]) -> String {
    if bytes.starts_with(&[0xFE, 0xFF]) {
        let units: Vec<u16> =
            bytes[2..].chunks_exact(2).map(|pair| u16::from_be_bytes([pair[0], pair[1]])).collect();
        return String::from_utf16_lossy(&units);
    }
    if bytes.starts_with(&[0xFF, 0xFE]) {
        let units: Vec<u16> =
            bytes[2..].chunks_exact(2).map(|pair| u16::from_le_bytes([pair[0], pair[1]])).collect();
        return String::from_utf16_lossy(&units);
    }
    String::from_utf8_lossy(bytes).into_owned()
}

fn extract_xmp(doc: &Document) -> Option<String> {
    let catalog = doc.catalog().ok()?;
    let object = catalog.get(b"Metadata").ok()?;
    let (_, object) = doc.dereference(object).ok()?;
    let stream = object.as_stream().ok()?;
    let bytes = stream.get_plain_content().ok()?;
    Some(String::from_utf8_lossy(&bytes).into_owned())
}

fn xmp_value(xml: &str, tag: &str) -> Option<String> {
    let open_start = xml.find(&format!("<{tag}"))?;
    let open_end = xml[open_start..].find('>')? + open_start + 1;
    let close = xml[open_end..].find(&format!("</{tag}>"))? + open_end;
    let inner = &xml[open_end..close];
    let text = strip_xml_tags(inner);
    let trimmed = text.trim();
    if trimmed.is_empty() {
        None
    } else {
        Some(trimmed.to_string())
    }
}

fn strip_xml_tags(value: &str) -> String {
    let mut result = String::new();
    let mut in_tag = false;
    for ch in value.chars() {
        match ch {
            '<' => in_tag = true,
            '>' => in_tag = false,
            _ if !in_tag => result.push(ch),
            _ => {}
        }
    }
    result
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
}

fn xmp_attribute(xml: &str, name: &str) -> Option<String> {
    let start = xml.find(name)?;
    let mut rest = xml[start + name.len()..].trim_start();
    rest = rest.strip_prefix('=')?;
    rest = rest.trim_start();
    let quote = rest.chars().next()?;
    if quote == '\'' || quote == '"' {
        let rest = &rest[quote.len_utf8()..];
        let end = rest.find(quote)?;
        return Some(rest[..end].trim().to_string());
    }
    let end = rest.find(|c: char| c.is_whitespace() || c == '>' || c == '/').unwrap_or(rest.len());
    let value = rest[..end].trim();
    if value.is_empty() {
        None
    } else {
        Some(value.to_string())
    }
}

fn detect_pdf_a_level(text: &str) -> Option<PdfALevel> {
    let part = xmp_attribute(text, "pdfaid:part")?;
    let conformance = xmp_attribute(text, "pdfaid:conformance")?;
    match (part.as_str(), conformance.as_str()) {
        ("1", "A") => Some(PdfALevel::PdfA1a),
        ("1", "B") => Some(PdfALevel::PdfA1b),
        ("2", "A") => Some(PdfALevel::PdfA2a),
        ("2", "B") => Some(PdfALevel::PdfA2b),
        ("2", "U") => Some(PdfALevel::PdfA2u),
        ("3", "A") => Some(PdfALevel::PdfA3a),
        ("3", "B") => Some(PdfALevel::PdfA3b),
        ("3", "U") => Some(PdfALevel::PdfA3u),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_detect_pdf_a_level_single_quotes() {
        let xml = "<rdf:Description pdfaid:part='2' pdfaid:conformance='B'/>";
        assert_eq!(detect_pdf_a_level(xml), Some(PdfALevel::PdfA2b));
    }

    #[test]
    fn test_detect_pdf_a_level_double_quotes() {
        let xml = "<rdf:Description pdfaid:part=\"3\" pdfaid:conformance=\"U\"/>";
        assert_eq!(detect_pdf_a_level(xml), Some(PdfALevel::PdfA3u));
    }

    #[test]
    fn test_xmp_value() {
        let xml = "<dc:title><rdf:Alt><rdf:li xml:lang='x-default'>My Title</rdf:li></rdf:Alt></dc:title>";
        assert_eq!(xmp_value(xml, "dc:title").as_deref(), Some("My Title"));
    }
}
