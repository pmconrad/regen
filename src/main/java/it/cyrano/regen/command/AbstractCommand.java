/* (C) 2026 Peter Conrad <conrad@quisquis.de>
 *
 * This file is part of ReGen.
 *
 * ReGen is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * ReGen is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Foobar.  If not, see <http://www.gnu.org/licenses/>.
 */
package it.cyrano.regen.command;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.mustangproject.FileAttachment;
import org.mustangproject.Invoice;
import org.mustangproject.ZUGFeRD.Profiles;
import org.mustangproject.ZUGFeRD.ZUGFeRD2PullProvider;
import org.mustangproject.ZUGFeRD.ZUGFeRDExporterFromA3;
import picocli.CommandLine;

import javax.annotation.Nullable;
import javax.xml.XMLConstants;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.Callable;

@Slf4j
public abstract class AbstractCommand implements Callable<Integer> {
    static final FileAttribute<Set<PosixFilePermission>> RW_USER = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"));
    final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");

    static class Attachment {
        @Getter
        @CommandLine.Option(names = { "-a", "--attach" }, description = "Attachment filename", required = true)
        String filename;

        @CommandLine.Option(names = { "-at", "--attachment-type" }, description = "Attachment mime type")
        @Nullable String mimeType;

        @CommandLine.Option(names = { "-ar", "--attachment-relation" }, defaultValue = "Supplement",
                description = "Attachment relation")
        @Nullable String relation;

        @CommandLine.Option(names = { "-A", "--attach-as-pdf" }, description = "Also append the attachment to the invoice PDF instead of only embedding it")
        boolean attachAsPdf;
    }

    @CommandLine.Option(names = { "-R", "--reference-number" }, description = "Reference number (aka Leitweg-ID)", defaultValue = "-")
    String reference;

    @CommandLine.Option(names = { "--TEST-I_KNOW_WHAT_IM_DOING" }, hidden = true)
    boolean testOnly;

    Date toDate(LocalDate date) {
        var time = date.atTime(LocalTime.MIDNIGHT);
        return new Date(time.atZone(TimeZone.getDefault().toZoneId()).toEpochSecond() * 1000);
    }

    String generateInvoiceNumber(LocalDate invoiceDate) {
        return dateFormat.format(toDate(invoiceDate));
    }

    Path generateZugferdPdf(Invoice invoice, @Nullable List<Attachment> attachments, @Nullable Path stylesheet, Path generator)
            throws IOException, TransformerException {
        if (testOnly) { invoice.setTestIndicator(); }
        var xml = generateXml(invoice);
        xml = transform(xml, stylesheet);
        var pdf = generatePdf(xml, generator);
        List<Attachment> attachmentsToAppend = (attachments == null ? Collections.emptyList()
                : attachments.stream()
                .filter(a -> a.attachAsPdf)
                .toList());
        appendAttachments(pdf, attachmentsToAppend);
        try (var ze = new ZUGFeRDExporterFromA3()) {
            ze.setProfile(Profiles.getByName(testOnly ? "Extended" : "XRechnung"));
            ze.load(pdf.toString());
            ze.setProducer("ReGen");
            ze.setCreator(System.getProperty("user.name"));
            if (attachments != null) {
                for (var att : attachments) {
                    ze.attachFile(createAttachment(att));
                }
            }
            ze.setTransaction(invoice);
            Path outFile = Paths.get(invoice.getNumber() + ".pdf");
            Path tmpFile = Files.createTempFile(Paths.get("."), invoice.getNumber(), ".tmp");
            ze.export(tmpFile.toString());
            if (Files.exists(outFile)) {
                throw new IllegalStateException("Won't overwrite existing invoice " + outFile + "!");
            }
            Files.move(tmpFile, outFile, StandardCopyOption.ATOMIC_MOVE);
            return outFile;
        }
    }

    byte[] generateXml(Invoice invoice) {
        ZUGFeRD2PullProvider zf2p = new ZUGFeRD2PullProvider();
        zf2p.setProfile(Profiles.getByName("XRechnung"));
        zf2p.generateXML(invoice);
        return zf2p.getXML();
    }

    @SuppressWarnings("java:S106")
    Path generatePdf(byte[] invoice, Path generator) throws IOException {
        var process = Runtime.getRuntime().exec(new String[] { generator.toString() });
        var tempPdf = Files.createTempFile("invoice-", ".pdf", RW_USER);
        try {
            process.getOutputStream().write(invoice);
            process.getOutputStream().close();
            byte[] buffer = new byte[1024];
            int read;
            var is = process.getInputStream();
            var es = process.getErrorStream();
            try (var os = Files.newOutputStream(tempPdf)) {
                while (is.available() > 0 || es.available() > 0 || process.isAlive()) {
                    if (is.available() > 0) {
                        read = is.read(buffer, 0, Math.min(buffer.length, is.available()));
                        os.write(buffer, 0, read);
                    } else if (es.available() > 0) {
                        read = es.read(buffer, 0, Math.min(buffer.length, es.available()));
                        System.err.write(buffer, 0, read);
                    } else {
                        try {
                            Thread.sleep(10);
                        } catch (InterruptedException ignore) {}
                    }
                }
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException("Generator process failed with error code " + process.exitValue());
            }
            return tempPdf;
        } catch (RuntimeException | IOException e) {
            Files.deleteIfExists(tempPdf);
            throw e;
        } finally {
            process.destroy();
        }
    }

    byte[] transform(byte[] xml, @Nullable Path stylesheet) throws TransformerException, IOException {
        if (stylesheet == null) return xml;
        var xslt = new StreamSource(stylesheet.toFile());
        var transformerFactory = TransformerFactory.newDefaultInstance();
        transformerFactory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var transformer = transformerFactory.newTransformer(xslt);
        try (var os = new ByteArrayOutputStream()) {
            var result = new StreamResult(os);
            transformer.transform(new StreamSource(new ByteArrayInputStream(xml)), result);
            return os.toByteArray();
        }
    }

    void appendAttachments(Path pdf, List<NewInvoice.Attachment> attachments) throws IOException {
        var tempPdf = Files.createTempFile("invoice-", ".pdf", RW_USER);
        var merger = new PDFMergerUtility();
        try {
            merger.setDestinationFileName(tempPdf.toString());
            merger.addSource(pdf.toFile());
            attachments.stream()
                    .map(NewInvoice.Attachment::getFilename)
                    .forEach(f -> {
                        try {
                            merger.addSource(f);
                        } catch (FileNotFoundException e) {
                            throw new IllegalStateException(e);
                        }
                    });
            merger.mergeDocuments(null);
            Files.move(tempPdf, pdf, StandardCopyOption.ATOMIC_MOVE);
        } catch (IllegalStateException e) {
            if (e.getCause() instanceof IOException ex) {
                throw ex;
            }
            throw e;
        } finally {
            Files.deleteIfExists(tempPdf);
        }
    }

    FileAttachment createAttachment(NewInvoice.Attachment attachment) throws IOException {
        var att = new FileAttachment(attachment.filename,
                attachment.mimeType != null ? attachment.mimeType : detectMimeType(attachment.filename),
                attachment.relation, null);
        var path = Paths.get(attachment.filename);
        var size = Files.size(path);
        if (size > Integer.MAX_VALUE) { throw new IllegalArgumentException("Can't attach file " + path + " - too large"); }
        try (var is = Files.newInputStream(path)) {
            var bytes = new byte[(int) size];
            var read = is.read(bytes);
            if (read != bytes.length) {
                throw new IllegalStateException("Incomplete read of " + path);
            }
            att.setData(bytes);
        }
        return att;
    }

    String detectMimeType(String filename) {
        String lc = filename.toLowerCase();
        if (lc.endsWith(".pdf")) { return "application/pdf"; }
        if (lc.endsWith(".txt")) { return "text/plain"; }
        if (lc.endsWith(".html")) { return "text/html"; }
        if (lc.endsWith(".xml")) { return "application/xml"; }
        if (lc.endsWith(".json")) { return "application/json"; }
        log.warn("Failed to determine MIME type of {}", filename);
        return "application/octet-stream";
    }
}
