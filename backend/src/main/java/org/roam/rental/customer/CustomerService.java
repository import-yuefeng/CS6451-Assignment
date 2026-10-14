package org.roam.rental.customer;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;

import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Customer;
import org.roam.rental.customer.CustomerDtos.Customer.Checks;
import org.roam.rental.customer.CustomerDtos.Customer.CustomerCheck;
import org.roam.rental.customer.CustomerDtos.CustomersResponse;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;
import org.roam.rental.customer.CustomerDtos.LicenseUploadResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** The customer subsystem: the four eligibility checks (age, license, rental history, payment card) and the staff view of customers. */
@Service
public class CustomerService {

    private final CustomerRepository repository;

    public CustomerService(CustomerRepository repository) {
        this.repository = repository;
    }

    /**
     * Run the four checks for this driver and trip. {@code eligible=false} is a normal 200 answer.
     * <ul>
     *   <li>age at pick-up: &lt;21 fail, 21–24 warn (young-driver fee), else pass</li>
     *   <li>license expiry (YYYY-MM): before pick-up month fail, during trip warn, else pass</li>
     *   <li>history: blocked customers fail</li>
     *   <li>payment: the account needs a card that can cover the €300 hold</li>
     * </ul>
     * When not eligible, also fill heldUntil, headline, explanation and fixes (upload_license / change_driver / call).
     */
    // TODO: run the four checks. Always answers "all passed".
    public EligibilityResponse checkEligibility(Driver driver, TripQuery trip, SessionUser user) {
        List<Check> checks = List.of(
                new Check("age", "Age", CheckStatus.PASS, "25 or older, so no young-driver fee"),
                new Check("license", "Driver’s license", CheckStatus.PASS, "Germany · valid until 2029-03"),
                new Check("history", "Rental history", CheckStatus.PASS, "No issues on record"),
                new Check("payment", "Payment card", CheckStatus.PASS, "Visa ending 4417 can cover the €300 hold"));
        return new EligibilityResponse(true, checks, null, null, null, null);
    }

    /**
     * Store a renewed license photo/PDF and update the customer's driver profile.
     * 422 field {@code file}: missing, not JPG/PNG/HEIC/WebP/PDF, or over 10 MB.
     * Returns verified, or pending_review when a person has to look at it.
     */
    // TODO: validate and store the file and update the driver profile. Ignores the file and answers "verified".
    public LicenseUploadResponse uploadLicense(MultipartFile file, String licenseNumber, SessionUser user) {
        return new LicenseUploadResponse("verified", "B072RX49104", "Germany", "2036-10");
    }

    /** Staff list with each customer's four check results; search matches the name. Default page size 25. */
    // TODO: search and paging (cursor / limit). Returns every customer.
    public CustomersResponse list(String search, String cursor, Integer limit) {
        List<Customer> all = new ArrayList<>();
        for (CustomerRecord record : repository.findAll()) {
            all.add(toCustomer(record));
        }
        return new CustomersResponse(all, null, all.size());
    }

    /**
     * Manager lifts a block. 404 unknown id; 422 field {@code note} when shorter than 10 characters.
     * Result becomes "review", history check "warn · Block lifted", and an audit entry is added.
     */
    // TODO: validate the note and lift the block. Only finds the customer and returns them unchanged.
    public Customer unblock(String customerId, String note, SessionUser manager) {
        CustomerRecord customer = repository.findById(customerId);
        if (customer == null) {
            throw ApiException.notFound("Customer");
        }
        return toCustomer(customer);
    }

    // TODO: the four checks are placeholders: licence and age always pass; history and payment
    // only show the stored flags. Replace them with the real eligibility checks.
    private static Customer toCustomer(CustomerRecord c) {
        int age = Period.between(c.dateOfBirth(), LocalDate.now()).getYears();
        Checks checks = new Checks(
                new CustomerCheck(CheckStatus.PASS, "to " + c.licenseExpiry()),
                new CustomerCheck(CheckStatus.PASS, String.valueOf(age)),
                c.blocked() ? new CustomerCheck(CheckStatus.FAIL, "Blocked") : new CustomerCheck(CheckStatus.PASS, "Clear"),
                c.cardOnFile() ? new CustomerCheck(CheckStatus.PASS, "Card on file") : new CustomerCheck(CheckStatus.FAIL, "No card"));
        return new Customer(c.id(), c.firstName() + " " + c.lastName(), c.tier(), c.since(), c.rentals(), checks,
                c.blocked() ? "blocked" : "eligible", c.blockReason(), List.of());
    }
}
