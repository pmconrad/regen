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

import it.cyrano.regen.MyVersionProvider;
import lombok.extern.slf4j.Slf4j;
import org.mustangproject.Invoice;
import org.mustangproject.ReferencedDocument;
import org.mustangproject.ZUGFeRD.ZUGFeRDImporter;
import org.mustangproject.ZUGFeRD.model.DocumentCodeTypeConstants;
import picocli.CommandLine;

import javax.annotation.Nullable;
import javax.xml.transform.TransformerException;
import javax.xml.xpath.XPathExpressionException;
import java.io.IOException;
import java.nio.file.Path;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.List;

@CommandLine.Command(name = "cancel", description = "Creates a new cancellation 'credit note' named '<invoice-number>.pdf for a given invoice.'. Refuses to overwrite an existing file of the same name.",
        mixinStandardHelpOptions = true, versionProvider = MyVersionProvider.class)
@Slf4j
public class Cancellation extends AbstractCommand {

    @CommandLine.Option(names = { "-R", "--reference-number" }, description = "Reference number (aka Leitweg-ID)")
    @Nullable String reference;

    @CommandLine.Option(names = { "-N", "--invoice-number" },
            description = "Invoice (cancellation) number, defaults to cancellation date in YYYY-MM-DD format")
    @Nullable String number;

    @CommandLine.Option(names = { "-D", "--cancellation-date" },
            description = "Cancellation date, default: today")
    @Nullable LocalDate cancellationDate;

    @CommandLine.Option(names = { "-X", "--xsl" },
            description = "Filename containing stylesheet to preprocess the generated XML before calling the external PDF generator program")
    @Nullable Path stylesheet;

    @CommandLine.Option(names = { "-G", "--generator" }, required = true,
            description = "Path to a program that reads (preprocessed) input on stdin and writes a PDF invoice to stdout")
    Path generator;

    @CommandLine.Parameters(description = "Filename of invoice to cancel")
    Path originalInvoice;

    @Override
    @SuppressWarnings("java:S106")
    public Integer call() throws ParseException, XPathExpressionException, IOException, TransformerException {
        var invoice = loadOriginal(originalInvoice);
        turnInvoiceIntoCancellation(invoice);
        var filename = generateZugferdPdf(invoice, null, stylesheet, generator);
        System.out.println("Generated " + filename);
        return 0;
    }

    Invoice loadOriginal(Path originalInvoice) throws XPathExpressionException, ParseException {
        var importer = new ZUGFeRDImporter();
        importer.setPDFFilename(originalInvoice.toString());
        var invoice = importer.extractInvoice();
        if (!DocumentCodeTypeConstants.INVOICE.equals(invoice.getDocumentCode())) {
            throw new IllegalArgumentException("Invoice to cancel has unsupported document code " + invoice.getDocumentCode());
        }
        return invoice;
    }

    void turnInvoiceIntoCancellation(Invoice invoice) {
        if (cancellationDate == null) { cancellationDate = LocalDate.now(); }
        invoice.setCreditNote(invoice.getNumber());
        invoice.getInvoiceReferencedDocuments().get(0).setFormattedIssueDateTime(invoice.getIssueDate());
        invoice.setIssueDate(toDate(cancellationDate));
        invoice.setNumber(number != null ? number : generateInvoiceNumber(cancellationDate));
        if (reference != null) { invoice.setReferenceNumber(reference); }
    }
}
