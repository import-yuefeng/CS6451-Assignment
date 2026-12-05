package org.roam.rental.payment.interceptor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Concrete interceptor: an audit trail. Writes one line per card operation (approved, declined or blocked)
 * to the log, and keeps the lines in memory so they can be checked in tests.
 */
@Component
public class AuditLogInterceptor implements PaymentInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuditLogInterceptor.class);

    private final List<String> lines = Collections.synchronizedList(new ArrayList<>());

    @Override
    public void beforeOperation(PaymentContext context) {
        write("start " + describe(context));
    }

    @Override
    public void afterOperation(PaymentContext context) {
        String outcome;
        if (context.isRejected()) {
            outcome = "blocked (" + context.rejectionReason() + ")";
        } else if (context.response().approved()) {
            outcome = "approved " + context.response().reference();
        } else {
            outcome = "declined";
        }
        write(outcome + " " + describe(context));
    }

    /** What has been written so far, oldest first. */
    public List<String> lines() {
        return List.copyOf(lines);
    }

    private void write(String line) {
        lines.add(line);
        log.info("payment {}", line);
    }

    private static String describe(PaymentContext context) {
        return context.operation().json() + " " + safe(context.bookingRef()) + " €" + context.amount();
    }

    /**
     * The booking ref comes from the request URL, so a caller could put a line break in it and forge extra
     * log lines (log injection). Replace line breaks and tabs before the value reaches the log.
     */
    private static String safe(String value) {
        return value == null ? null : value.replaceAll("[\n\r\t]", "_");
    }
}
