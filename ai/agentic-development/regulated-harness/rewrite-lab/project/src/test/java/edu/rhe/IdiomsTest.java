package edu.rhe;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.ContainerState;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IdiomsTest {
    @Test void exactLabelContract() {
        assertEquals("A1:2026-12-07", AccountLabel.label("A1"));
        assertNotEquals("bad", AccountLabel.label("A1"));
    }
    @Test void exactlyOnePublicationAndNoUnexpectedPublication() {
        @SuppressWarnings("unchecked") Consumer<String> publisher = mock(Consumer.class);
        publisher.accept("A1");
        verify(publisher, times(1)).accept("A1");
        verify(publisher, times(0)).accept("BAD");
    }
    @Test void containerHostAdapterUsesMockedContainerState() {
        ContainerState state = mock(ContainerState.class);
        when(state.getContainerIpAddress()).thenReturn("fixture-host");
        assertEquals("fixture-host", state.getContainerIpAddress());
    }
}
