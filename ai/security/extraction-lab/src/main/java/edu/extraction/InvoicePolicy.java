package edu.extraction;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import java.math.*;
import java.time.*;
import java.util.*;

/** Actual Jakarta provider + separate domain arithmetic. Never authorizes payment. */
public final class InvoicePolicy implements AutoCloseable {
    public enum Problem { CONSTRAINT, OLD_DATE, DUPLICATE_LINE, UNSUPPORTED_TAX_RATE, NET_MISMATCH, TAX_MISMATCH, TOTAL_MISMATCH, AMOUNT_LIMIT }
    private static final BigDecimal MAX=new BigDecimal("1000000.00");
    private static final Set<BigDecimal> RATES=Set.of(new BigDecimal("0.00"),new BigDecimal("0.20"));
    private final Clock clock;
    private final ValidatorFactory factory;
    private final Validator validator;
    public InvoicePolicy(Clock clock) {
        this.clock=Objects.requireNonNull(clock);
        factory=Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator())
            .clockProvider(()->this.clock).buildValidatorFactory();
        validator=factory.getValidator();
    }
    public Set<Problem> validate(Invoice invoice) {
        // Do not calculate from incomplete, null, oversized or otherwise invalid objects.
        if(invoice==null || !validator.validate(invoice).isEmpty()) return Set.of(Problem.CONSTRAINT);
        Set<Problem> problems=EnumSet.noneOf(Problem.class);
        if(invoice.date().isBefore(LocalDate.now(clock).minusYears(2))) problems.add(Problem.OLD_DATE);
        if(invoice.lines().stream().map(Invoice.Line::lineId).distinct().count()!=invoice.lines().size())
            problems.add(Problem.DUPLICATE_LINE);
        if(RATES.stream().noneMatch(r->r.compareTo(invoice.taxRate())==0)) problems.add(Problem.UNSUPPORTED_TAX_RATE);
        BigDecimal net=invoice.lines().stream().map(line->line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())))
            .reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal tax=net.multiply(invoice.taxRate()).setScale(2,RoundingMode.HALF_UP);
        if(net.compareTo(invoice.net())!=0) problems.add(Problem.NET_MISMATCH);
        if(tax.compareTo(invoice.tax())!=0) problems.add(Problem.TAX_MISMATCH);
        if(net.add(tax).compareTo(invoice.total())!=0) problems.add(Problem.TOTAL_MISMATCH);
        if(net.compareTo(MAX)>0 || invoice.total().compareTo(MAX)>0) problems.add(Problem.AMOUNT_LIMIT);
        return Set.copyOf(problems);
    }
    @Override public void close() {factory.close();}

    public enum Operation { ADD, MULTIPLY }
    public static BigDecimal calculate(Operation op,BigDecimal a,BigDecimal b) {
        // Fixed capability only: no expression parsing, shell or generated code.
        if(op==null || !bounded(a) || !bounded(b)) throw new IllegalArgumentException("CALCULATOR_OPERAND");
        BigDecimal result=switch(op) {case ADD -> a.add(b);case MULTIPLY -> a.multiply(b);};
        if(!bounded(result.stripTrailingZeros())) throw new IllegalArgumentException("CALCULATOR_RESULT");
        return result.setScale(2,RoundingMode.HALF_UP);
    }
    private static boolean bounded(BigDecimal x) {
        return x!=null && Math.abs((long)x.scale())<=8 && x.precision()<=12
            && x.signum()>=0 && x.compareTo(MAX)<=0;
    }
}
