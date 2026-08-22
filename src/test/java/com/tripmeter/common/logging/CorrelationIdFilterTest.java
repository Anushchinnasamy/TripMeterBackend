package com.tripmeter.common.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    @Test
    void generatesAFreshIdWhenNoneSupplied() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/vehicles");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new CorrelationIdFilter().doFilter(request, response, chain);

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isNotBlank();
        verify(chain).doFilter(request, response);
    }

    @Test
    void reusesTheCallerSuppliedId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/vehicles");
        request.addHeader(CorrelationIdFilter.HEADER, "caller-supplied-id");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new CorrelationIdFilter().doFilter(request, response, chain);

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo("caller-supplied-id");
    }

    @Test
    void mdcIsClearedAfterTheRequestCompletes() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/vehicles");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new CorrelationIdFilter().doFilter(request, response, chain);

        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void blankOrOverlongIncomingIdIsIgnoredInFavorOfAFreshOne() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/vehicles");
        request.addHeader(CorrelationIdFilter.HEADER, "x".repeat(200));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new CorrelationIdFilter().doFilter(request, response, chain);

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).hasSizeLessThan(200);
    }
}
