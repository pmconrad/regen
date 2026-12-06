/* (C) 2024,2026 Peter Conrad <conrad@quisquis.de>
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
import it.cyrano.regen.data.Product;
import it.cyrano.regen.data.TradeParty;
import it.cyrano.regen.util.YamlHelper;
import lombok.extern.slf4j.Slf4j;
import org.mustangproject.Invoice;
import org.mustangproject.Item;
import picocli.CommandLine;

import javax.annotation.Nullable;
import javax.xml.transform.TransformerException;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.*;

@CommandLine.Command(name = "invoice", description = "Generates a new ZUGfERD invoice '<invoice-number>.pdf'. Refuses to overwrite an existing file of the same name.",
                     mixinStandardHelpOptions = true, versionProvider = MyVersionProvider.class)
@Slf4j
public class NewInvoice extends AbstractCommand {

    static class Due {
        @CommandLine.Option(names = { "-pu", "--payable-until" }, description = "Due date")
        @Nullable LocalDate dueDate;

        @CommandLine.Option(names = { "-pw", "--payable-within" }, description = "Due after this many days")
        @Nullable Integer dueDays;
    }

    static class ItemPrice {
        @CommandLine.Option(names = { "-in", "--net-price" }, description = "Item's net price")
        @Nullable BigDecimal net;

        @CommandLine.Option(names = { "-ig", "--gross-price" }, description = "Item's gross price")
        @Nullable BigDecimal gross;
    }

    static class InvoiceItem {
        @CommandLine.Option(names = { "-ip", "--product" }, description = "Item's product ID in database", required = true)
        String product;

        @CommandLine.ArgGroup
        @Nullable ItemPrice price;

        @CommandLine.Option(names = { "-iq", "--quantity" }, description = "Item's quantity", required = true)
        BigDecimal quantity;
    }

    @CommandLine.Option(names = { "-C", "--currency" }, defaultValue = "EUR",
                        description = "Currency for all amounts")
    String currency;

    @CommandLine.Option(names = { "-R", "--reference-number" }, required = true,
                        description = "Reference number (aka Leitweg-ID)")
    String reference;

    @CommandLine.Option(names = { "-N", "--invoice-number" },
                        description = "Invoice number, defaults to invoice date in YYYY-MM-DD format")
    @Nullable String number;

    @CommandLine.Option(names = { "-P", "--products" }, required = true,
                        description = "Filename of products database (in yaml format)")
    String productsFile;

    @CommandLine.Option(names = { "-D", "--invoice-date" },
                        description = "Invoice date, default: today")
    @Nullable LocalDate invoiceDate;

    @CommandLine.ArgGroup(multiplicity = "1")
    Due dueDate;

    @CommandLine.Option(names = { "-dd", "--delivery-date" }, required = true,
                        description = "Delivery date, can be 'YYYY-MM-DD', 'YYYY-MM', 'YYYY' or a period with start and end dates 'YYYY-MM[-DD]...YYYY-MM[-DD]'")
    String delivered;

    @CommandLine.Option(names = { "-s", "--sender" }, required = true,
                        description = "Filename containing sender data in YAML format")
    String sender;

    @CommandLine.Option(names = { "-r", "--recipient" }, required = true,
                        description = "Filename containing recipient data in YAML format")
    String recipient;

    @CommandLine.ArgGroup(multiplicity = "1..", exclusive = false)
    @Nullable List<InvoiceItem> items;

    @CommandLine.ArgGroup(multiplicity = "0..", exclusive = false)
    @Nullable List<Attachment> attachments;

    @CommandLine.Option(names = { "-X", "--xsl" },
                        description = "Filename containing stylesheet to preprocess the generated XML before calling the external PDF generator program")
    @Nullable Path stylesheet;

    @CommandLine.Option(names = { "-G", "--generator" }, required = true,
                        description = "Path to a program that reads (preprocessed) input on stdin and writes a PDF invoice to stdout")
    Path generator;

    @Override
    @SuppressWarnings("java:S106")
    public Integer call() throws IOException, ParseException, TransformerException {
        var products = loadProducts();
        var invoice = generateInvoice(products);
        var filename = generateZugferdPdf(invoice, attachments, stylesheet, generator);
        System.out.println("Generated " + filename);
        return 0;
    }

    Map<String, Product> loadProducts() throws IOException {
        return YamlHelper.readMap(productsFile, Product.class);
    }

    Invoice generateInvoice(Map<String, Product> products) throws IOException, ParseException {
        if (items == null || items.isEmpty()) { throw new IllegalStateException("no items given, can't create an empty invoice"); }
        var invoice = new Invoice();
        invoice.setCurrency(currency);
        if (invoiceDate == null) { invoiceDate = LocalDate.now(); }
        invoice.setIssueDate(toDate(invoiceDate));
        addDeliveryDate(invoice);
        if (dueDate.dueDate != null) {
            invoice.setDueDate(toDate(dueDate.dueDate));
        } else if (dueDate.dueDays != null) {
            Calendar cal = new GregorianCalendar();
            cal.setTime(toDate(invoiceDate));
            cal.add(Calendar.DAY_OF_MONTH, dueDate.dueDays);
            invoice.setDueDate(cal.getTime());
        } else {
            throw new IllegalStateException("dueDate has not been set");
        }
        invoice.setNumber(number != null ? number : generateInvoiceNumber(invoiceDate));
        invoice.setSender(YamlHelper.read(sender, TradeParty.class).get());
        invoice.setRecipient(YamlHelper.read(recipient, TradeParty.class).get());
        invoice.setReferenceNumber(reference);
        items.stream()
                .map(item -> toItem(item, products.get(item.product)))
                .forEach(invoice::addItem);
        return invoice;
    }

    void addDeliveryDate(Invoice invoice) throws ParseException {
        Calendar start;
        Calendar end;
        switch (delivered.length()) {
            case 10:
                invoice.setDeliveryDate(dateFormat.parse(delivered));
                return;
            case 4:
                start = new GregorianCalendar();
                start.setTime(dateFormat.parse(delivered + "-01-01"));
                end = new GregorianCalendar();
                end.setTime(start.getTime());
                end.add(Calendar.YEAR, 1);
                break;
            case 7:
                start = new GregorianCalendar();
                start.setTime(dateFormat.parse(delivered + "-01"));
                end = new GregorianCalendar();
                end.setTime(start.getTime());
                end.add(Calendar.MONTH, 1);
                break;
            case 17:
                start = new GregorianCalendar();
                start.setTime(dateFormat.parse(delivered.substring(0, 7) + "-01"));
                end = new GregorianCalendar();
                end.setTime(dateFormat.parse(delivered.substring(10) + "-01"));
                end.add(Calendar.MONTH, 1);
                break;
            case 23:
                start = new GregorianCalendar();
                start.setTime(dateFormat.parse(delivered.substring(0, 10)));
                end = new GregorianCalendar();
                end.setTime(dateFormat.parse(delivered.substring(13)));
                end.add(Calendar.DAY_OF_MONTH, 1);
                break;
            default:
                throw new IllegalArgumentException("Bad delivery date, use YYYY or YYYY-MM or YYYY-MM-DD or YYYY-MM...YYYY-MM or YYYY-MM-DD...YYYY-MM-DD");
        }
        end.add(Calendar.MILLISECOND, -1);
        invoice.setDetailedDeliveryPeriod(start.getTime(), end.getTime());
    }

    Item toItem(NewInvoice.InvoiceItem item, @Nullable Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Unknown product ID in item: " + item.product);
        }
        var invoiceItem = new Item();
        invoiceItem.setProduct(product.get());
        if (item.price != null && item.price.net != null) {
            invoiceItem.setPrice(item.price.net);
        } else if (item.price != null && item.price.gross != null) {
            invoiceItem.setGrossPrice(item.price.gross);
        } else if (product.getNetPricePerUnit() != null) {
            invoiceItem.setPrice(product.getNetPricePerUnit());
        } else if (product.getGrossPricePerUnit() != null) {
            invoiceItem.setGrossPrice(product.getGrossPricePerUnit());
        }
        invoiceItem.setQuantity(item.quantity);
        return invoiceItem;
    }
}
