package com.monpetitatelier.service;

import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Map;
import java.util.TimeZone;

/**
 * Turns a PDF/A-3 rendering of an invoice into a Factur-X file: the XML is attached as
 * {@code factur-x.xml} (relationship « Data », listed in the catalog's /AF), and the XMP metadata
 * declares the PDF/A-3B conformance and the Factur-X extension schema.
 *
 * <p>The document information dictionary is rewritten with the same values as the XMP: PDF/A
 * rejects a file where the two disagree.
 */
@Component
public class FacturXPdfAssembler {

    static final String FX_NAMESPACE = "urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#";
    private static final String PRODUCER = "Mon Petit Atelier";

    public byte[] attach(byte[] pdfA3, byte[] xml, String title) throws IOException {
        try (PDDocument doc = PDDocument.load(pdfA3)) {
            Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris"));
            now.set(Calendar.MILLISECOND, 0);

            PDEmbeddedFile embedded = new PDEmbeddedFile(doc, new ByteArrayInputStream(xml));
            embedded.setSubtype("text/xml");
            embedded.setSize(xml.length);
            embedded.setCreationDate(now);
            embedded.setModDate(now);

            PDComplexFileSpecification spec = new PDComplexFileSpecification();
            spec.setFile(FacturXService.FILE_NAME);
            spec.setFileUnicode(FacturXService.FILE_NAME);
            spec.setFileDescription("Factur-X");
            spec.setEmbeddedFile(embedded);
            spec.setEmbeddedFileUnicode(embedded);
            spec.getCOSObject().setName(COSName.getPDFName("AFRelationship"), "Data");

            PDEmbeddedFilesNameTreeNode tree = new PDEmbeddedFilesNameTreeNode();
            tree.setNames(Map.of(FacturXService.FILE_NAME, spec));
            PDDocumentCatalog catalog = doc.getDocumentCatalog();
            PDDocumentNameDictionary names = catalog.getNames() != null
                    ? catalog.getNames() : new PDDocumentNameDictionary(catalog);
            names.setEmbeddedFiles(tree);
            catalog.setNames(names);

            COSArray associatedFiles = new COSArray();
            associatedFiles.add(spec);
            catalog.getCOSObject().setItem(COSName.getPDFName("AF"), associatedFiles);

            PDDocumentInformation info = new PDDocumentInformation();
            info.setTitle(title);
            info.setCreator(PRODUCER);
            info.setProducer(PRODUCER);
            info.setCreationDate(now);
            info.setModificationDate(now);
            doc.setDocumentInformation(info);

            PDMetadata metadata = new PDMetadata(doc);
            metadata.importXMPMetadata(xmp(title, now).getBytes(StandardCharsets.UTF_8));
            catalog.setMetadata(metadata);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static String xmp(String title, Calendar date) {
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
        iso.setTimeZone(date.getTimeZone());
        String when = iso.format(date.getTime());
        String safeTitle = escape(title);
        return """
                <?xpacket begin="﻿" id="W5M0MpCehiHzreSzNTczkc9d"?>
                <x:xmpmeta xmlns:x="adobe:ns:meta/">
                 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                  <rdf:Description rdf:about="" xmlns:pdfaid="http://www.aiim.org/pdfa/ns/id/">
                   <pdfaid:part>3</pdfaid:part>
                   <pdfaid:conformance>B</pdfaid:conformance>
                  </rdf:Description>
                  <rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
                   <dc:format>application/pdf</dc:format>
                   <dc:title><rdf:Alt><rdf:li xml:lang="x-default">%1$s</rdf:li></rdf:Alt></dc:title>
                  </rdf:Description>
                  <rdf:Description rdf:about="" xmlns:xmp="http://ns.adobe.com/xap/1.0/">
                   <xmp:CreatorTool>%3$s</xmp:CreatorTool>
                   <xmp:CreateDate>%2$s</xmp:CreateDate>
                   <xmp:ModifyDate>%2$s</xmp:ModifyDate>
                  </rdf:Description>
                  <rdf:Description rdf:about="" xmlns:pdf="http://ns.adobe.com/pdf/1.3/">
                   <pdf:Producer>%3$s</pdf:Producer>
                  </rdf:Description>
                  <rdf:Description rdf:about="" xmlns:fx="%4$s">
                   <fx:DocumentType>INVOICE</fx:DocumentType>
                   <fx:DocumentFileName>%5$s</fx:DocumentFileName>
                   <fx:Version>1.0</fx:Version>
                   <fx:ConformanceLevel>%6$s</fx:ConformanceLevel>
                  </rdf:Description>
                  <rdf:Description rdf:about=""
                    xmlns:pdfaExtension="http://www.aiim.org/pdfa/ns/extension/"
                    xmlns:pdfaSchema="http://www.aiim.org/pdfa/ns/schema#"
                    xmlns:pdfaProperty="http://www.aiim.org/pdfa/ns/property#">
                   <pdfaExtension:schemas>
                    <rdf:Bag>
                     <rdf:li rdf:parseType="Resource">
                      <pdfaSchema:schema>Factur-X PDFA Extension Schema</pdfaSchema:schema>
                      <pdfaSchema:namespaceURI>%4$s</pdfaSchema:namespaceURI>
                      <pdfaSchema:prefix>fx</pdfaSchema:prefix>
                      <pdfaSchema:property>
                       <rdf:Seq>
                        <rdf:li rdf:parseType="Resource">
                         <pdfaProperty:name>DocumentFileName</pdfaProperty:name>
                         <pdfaProperty:valueType>Text</pdfaProperty:valueType>
                         <pdfaProperty:category>external</pdfaProperty:category>
                         <pdfaProperty:description>The name of the embedded XML document</pdfaProperty:description>
                        </rdf:li>
                        <rdf:li rdf:parseType="Resource">
                         <pdfaProperty:name>DocumentType</pdfaProperty:name>
                         <pdfaProperty:valueType>Text</pdfaProperty:valueType>
                         <pdfaProperty:category>external</pdfaProperty:category>
                         <pdfaProperty:description>The type of the hybrid document in capital letters, e.g. INVOICE or ORDER</pdfaProperty:description>
                        </rdf:li>
                        <rdf:li rdf:parseType="Resource">
                         <pdfaProperty:name>Version</pdfaProperty:name>
                         <pdfaProperty:valueType>Text</pdfaProperty:valueType>
                         <pdfaProperty:category>external</pdfaProperty:category>
                         <pdfaProperty:description>The actual version of the standard applying to the embedded XML document</pdfaProperty:description>
                        </rdf:li>
                        <rdf:li rdf:parseType="Resource">
                         <pdfaProperty:name>ConformanceLevel</pdfaProperty:name>
                         <pdfaProperty:valueType>Text</pdfaProperty:valueType>
                         <pdfaProperty:category>external</pdfaProperty:category>
                         <pdfaProperty:description>The conformance level of the embedded XML document</pdfaProperty:description>
                        </rdf:li>
                       </rdf:Seq>
                      </pdfaSchema:property>
                     </rdf:li>
                    </rdf:Bag>
                   </pdfaExtension:schemas>
                  </rdf:Description>
                 </rdf:RDF>
                </x:xmpmeta>
                <?xpacket end="w"?>
                """.formatted(safeTitle, when, PRODUCER, FX_NAMESPACE, FacturXService.FILE_NAME,
                FacturXService.CONFORMANCE_LEVEL);
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
