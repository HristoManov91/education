package edu.extraction;

import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** A bounded JSON parser + exact structural contract, not a general JSON Schema engine. */
public final class StrictInvoiceJson {
    public static final int MAX_BYTES = 16_384;
    private static final Set<String> ROOT = Set.of("invoiceId","vendorId","date","currency","lines","net","taxRate","tax","total");
    private static final Set<String> LINE = Set.of("lineId","quantity","unitPrice");
    private final JsonFactory factory = JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(12)
            .maxNumberLength(32).maxStringLength(1024).build())
        .build();
    private final ObjectMapper mapper = new ObjectMapper(factory)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    public static final class Invalid extends IllegalArgumentException {
        public Invalid() {super("INVALID_INVOICE_JSON");}
    }
    private static void require(boolean valid) {if(!valid) throw new Invalid();}

    public Invoice parse(String raw) {
        try {
            require(raw != null && !raw.isBlank() && raw.length() <= MAX_BYTES
                && raw.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES);
            // Bound and constrain raw numeric lexemes before materializing decimals.
            // JSON itself permits exponents; this narrower contract does not.
            try (JsonParser parser = factory.createParser(raw)) {
                int tokens=0;
                for(JsonToken t; (t=parser.nextToken())!=null;) {
                    require(++tokens<=1024);
                    if(t.isNumeric()) require(parser.getText().matches("-?(0|[1-9][0-9]{0,9})(\\.[0-9]{1,8})?"));
                }
            }
            JsonNode root=mapper.readTree(raw);
            exact(root,ROOT);
            var lines=root.get("lines");
            require(lines.isArray() && !lines.isEmpty() && lines.size()<=20);
            List<Invoice.Line> values=new ArrayList<>();
            for(JsonNode node:lines) {
                exact(node,LINE);
                var qty=node.get("quantity");
                require(qty.isIntegralNumber() && qty.canConvertToInt());
                values.add(new Invoice.Line(text(node,"lineId").strip(),qty.intValue(),money(node,"unitPrice")));
            }
            // Ordering is not a business fact in this specific line-ID contract.
            values.sort(Comparator.comparing(Invoice.Line::lineId));
            String date=text(root,"date");
            require(date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"));
            return new Invoice(text(root,"invoiceId").strip(),text(root,"vendorId").strip(),
                LocalDate.parse(date,DateTimeFormatter.ISO_LOCAL_DATE),
                text(root,"currency").strip().toUpperCase(Locale.ROOT),values,
                money(root,"net"),money(root,"taxRate"),money(root,"tax"),money(root,"total"));
        } catch(Invalid e) {throw e;}
        catch(Exception e) {throw new Invalid();} // no raw untrusted JSON or exception message in public failure
    }

    private static void exact(JsonNode node,Set<String> fields) {
        require(node!=null && node.isObject() && node.size()==fields.size());
        for(String field:fields) require(node.hasNonNull(field));
    }
    private static String text(JsonNode node,String key) {
        var value=node.get(key);
        require(value.isTextual() && value.textValue().length()<=128);
        return value.textValue();
    }
    private static BigDecimal money(JsonNode node,String key) {
        var value=node.get(key);
        require(value.isNumber());
        return value.decimalValue().setScale(2,RoundingMode.UNNECESSARY);
    }
}
