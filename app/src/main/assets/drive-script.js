// Готварник → Google Drive
// Записва рецептите от приложението като Google Docs в папката ти.
// Deploy → New deployment → Web app → Execute as: Me, Who has access: Anyone
function doPost(e) {
  try {
    var d = JSON.parse(e.postData.contents);
    var doc;
    if (d.docId) {
      doc = DocumentApp.openById(d.docId);
      doc.setName(d.title);
      doc.getBody().clear();
    } else {
      doc = DocumentApp.create(d.title);
      DriveApp.getFileById(doc.getId()).moveTo(DriveApp.getFolderById(d.folderId));
    }
    var b = doc.getBody();
    b.getParagraphs()[0].setText(d.title).setHeading(DocumentApp.ParagraphHeading.HEADING1);
    (d.meta || []).forEach(function (m) { b.appendParagraph(m); });
    (d.intro || []).forEach(function (m) { b.appendParagraph(m); });
    b.appendParagraph('Продукти').setHeading(DocumentApp.ParagraphHeading.HEADING2);
    (d.ingredients || []).forEach(function (i) {
      if (i.group) b.appendParagraph(i.name).setHeading(DocumentApp.ParagraphHeading.HEADING3);
      else b.appendListItem(i.qty ? i.name + ' – ' + i.qty : i.name).setGlyphType(DocumentApp.GlyphType.BULLET);
    });
    b.appendParagraph('Приготвяне').setHeading(DocumentApp.ParagraphHeading.HEADING2);
    (d.steps || []).forEach(function (s) { b.appendListItem(s).setGlyphType(DocumentApp.GlyphType.NUMBER); });
    if ((d.notes || []).length) {
      b.appendParagraph('Бележки').setHeading(DocumentApp.ParagraphHeading.HEADING2);
      d.notes.forEach(function (n) { b.appendParagraph(n); });
    }
    doc.saveAndClose();
    return out({ ok: true, id: doc.getId() });
  } catch (err) {
    return out({ ok: false, error: String(err) });
  }
}
function doGet() { return out({ ok: true, app: 'gotvarnik' }); }
function out(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
