package org.roam.rental.booking;

import org.roam.rental.auth.Auth;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.booking.BookingDtos.Booking;
import org.roam.rental.booking.BookingDtos.CheckoutResponse;
import org.roam.rental.booking.BookingDtos.CreateBookingRequest;
import org.roam.rental.booking.BookingDtos.InspectionRequest;
import org.roam.rental.booking.BookingDtos.InspectionResult;
import org.roam.rental.booking.BookingDtos.StaffBookingDetail;
import org.roam.rental.booking.BookingDtos.StaffBookingsResponse;
import org.roam.rental.booking.BookingDtos.UpdateBookingRequest;
import org.roam.rental.payment.PaymentDtos.Ledger;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class BookingController {

    private final BookingService bookings;

    public BookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    // ---- customer ----

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public Booking create(@Valid @RequestBody CreateBookingRequest body, HttpServletRequest request) {
        SessionUser customer = Auth.requireCustomer(request);
        return bookings.create(body, customer);
    }

    @GetMapping("/bookings/{ref}")
    public Booking get(@PathVariable String ref, HttpServletRequest request) {
        SessionUser customer = Auth.requireCustomer(request);
        return bookings.get(ref, customer);
    }

    @PatchMapping("/bookings/{ref}")
    public Booking update(@PathVariable String ref, @RequestBody UpdateBookingRequest body, HttpServletRequest request) {
        SessionUser customer = Auth.requireCustomer(request);
        return bookings.update(ref, body, customer);
    }

    @PostMapping("/bookings/{ref}/cancel")
    public Booking cancel(@PathVariable String ref, HttpServletRequest request) {
        SessionUser customer = Auth.requireCustomer(request);
        return bookings.cancel(ref, customer);
    }

    @GetMapping("/bookings/{ref}/payments")
    public Ledger payments(@PathVariable String ref, HttpServletRequest request) {
        SessionUser customer = Auth.requireCustomer(request);
        return bookings.payments(ref, customer);
    }

    // ---- staff ----

    @GetMapping("/staff/bookings")
    public StaffBookingsResponse staffList(@RequestParam String location,
                                           @RequestParam(required = false) String stage,
                                           HttpServletRequest request) {
        SessionUser staff = Auth.requireStaff(request);
        return bookings.staffList(location, stage, staff);
    }

    @GetMapping("/staff/bookings/{ref}")
    public StaffBookingDetail staffDetail(@PathVariable String ref, HttpServletRequest request) {
        Auth.requireStaff(request);
        return bookings.staffDetail(ref);
    }

    @GetMapping("/staff/bookings/{ref}/payments")
    public Ledger staffPayments(@PathVariable String ref, HttpServletRequest request) {
        Auth.requireStaff(request);
        return bookings.staffPayments(ref);
    }

    @PostMapping("/staff/bookings/{ref}/checkout")
    public CheckoutResponse checkout(@PathVariable String ref, HttpServletRequest request) {
        Auth.requireStaff(request);
        return bookings.checkout(ref);
    }

    @PostMapping("/staff/bookings/{ref}/inspection")
    public InspectionResult inspection(@PathVariable String ref, @Valid @RequestBody InspectionRequest body,
                                       HttpServletRequest request) {
        Auth.requireStaff(request);
        return bookings.priceInspection(ref, body);
    }

    @PostMapping("/staff/bookings/{ref}/close")
    public Booking close(@PathVariable String ref, @Valid @RequestBody InspectionRequest body, HttpServletRequest request) {
        Auth.requireStaff(request);
        return bookings.close(ref, body);
    }
}
