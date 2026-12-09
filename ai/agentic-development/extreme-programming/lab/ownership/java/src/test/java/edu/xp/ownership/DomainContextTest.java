package edu.xp.ownership;

import org.junit.jupiter.api.Test;
import java.util.Objects;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;

class DomainContextTest {
    // Approved domain contract: no implicit required values.
    static final class Order {
        final Optional<String> note;
        final String name;
        final int quantity;
        Order(Optional<String> note,String name,int quantity) {
            this.note=Objects.requireNonNull(note,"note Optional");
            this.name=Objects.requireNonNull(name,"name");
            if(name.trim().isEmpty())throw new IllegalArgumentException("blank name");
            if(quantity<1)throw new IllegalArgumentException("quantity");
            this.quantity=quantity;
        }
    }
    // Explicit, scoped legacy transport convention. Never silently default required fields.
    static Order adapt(String legacyNote,String name,int quantity) {
        return new Order(Optional.ofNullable(legacyNote),name,quantity);
    }
    // Synthetic copied defaults; not a claim that a real model produced this source.
    static final class ContaminatedOrder {
        final Optional<String> note;
        final String name;
        final int quantity;
        ContaminatedOrder(Optional<String> note,String name,Integer quantity) {
            this.note=note==null?Optional.empty():note;
            this.name=name==null?"":name;
            this.quantity=quantity==null?1:quantity;
        }
    }
    @Test void validExplicitOptionalAndRequiredValuesPreserved() {
        Order order=new Order(Optional.empty(),"widget",2);
        assertEquals(Optional.empty(),order.note);
        assertEquals("widget",order.name);assertEquals(2,order.quantity);
        Order withNote=new Order(Optional.of("fragile"),"widget",1);
        assertEquals("fragile",withNote.note.get());
    }
    @Test void strictDomainRejectsImplicitMissingAndInvalidValues() {
        assertThrows(NullPointerException.class,()->new Order(null,"widget",1));
        assertThrows(NullPointerException.class,()->new Order(Optional.empty(),null,1));
        assertThrows(IllegalArgumentException.class,()->new Order(Optional.empty(),"  ",1));
        assertThrows(IllegalArgumentException.class,()->new Order(Optional.empty(),"widget",0));
        assertThrows(IllegalArgumentException.class,()->new Order(Optional.empty(),"widget",-1));
    }
    @Test void adapterNormalizesOnlyExplicitlyOptionalLegacyField() {
        Order order=adapt(null,"widget",3);
        assertEquals(Optional.empty(),order.note);
        assertEquals("widget",order.name);assertEquals(3,order.quantity);
        assertEquals(Optional.of("note"),adapt("note","widget",1).note);
        assertThrows(NullPointerException.class,()->adapt(null,null,1));
        assertThrows(IllegalArgumentException.class,()->adapt(null,"widget",0));
    }
    @Test void copiedDefaultsCompileAndConstructButViolateIndependentContract() {
        ContaminatedOrder copied=new ContaminatedOrder(null,null,null);
        assertEquals(Optional.empty(),copied.note);assertEquals(1,copied.quantity);
        assertEquals("",copied.name);
        // Oracle describes required data, not what the candidate happened to return.
        assertThrows(AssertionError.class,()->assertFalse(copied.name.trim().isEmpty(),"required name"));
        // A valid candidate preserves actual values rather than manufacturing them.
        assertEquals("widget",new Order(Optional.empty(),"widget",1).name);
    }
}
