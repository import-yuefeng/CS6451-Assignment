package org.roam.rental.customer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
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
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Fix;
import org.roam.rental.customer.eligibility.EligibilityChain;
import org.roam.rental.customer.eligibility.EligibilityContext;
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
    public EligibilityResponse checkEligibility(Driver driver, TripQuery trip, SessionUser user) {
        CustomerRecord customer = user == null ? null : repository.findById(user.id());
        List<Check> checks = EligibilityChain.runAll(contextFor(driver, trip, customer));
        if (EligibilityChain.isEligible(checks)) {
            return EligibilityResponse.ok(checks);
        }
        Check failed = checks.stream().filter(c -> c.status() == CheckStatus.FAIL).findFirst().orElseThrow();
        return new EligibilityResponse(false, checks, trip.from().minusHours(24), headline(failed),
                explanation(failed), fixesFor(failed));
    }

    /**
     * Everything the checks need, in one object. Extracted from checkEligibility.
     * A guest (not logged in, {@code customer == null}) has no block and no card on file.
     */
    private static EligibilityContext contextFor(Driver driver, TripQuery trip, CustomerRecord customer) {
        boolean known = customer != null;
        return new EligibilityContext(LocalDate.parse(driver.dateOfBirth()), YearMonth.parse(driver.licenseExpiry()),
                trip.from(), trip.to(), known && customer.blocked(), known ? customer.blockReason() : null,
                known && customer.cardOnFile());
    }

    private static String headline(Check failed) {
        return switch (failed.id()) {
            case "license" -> "We couldn’t confirm your license yet";
            case "age" -> "The main driver has to be 21 or older";
            case "history" -> "We can’t take this booking online";
            default -> "We need a card for the €300 hold";
        };
    }

    private static String explanation(Check failed) {
        return switch (failed.id()) {
            case "license" -> "The license on file has expired. That’s usually just a renewal that hasn’t reached us. "
                    + "Pick whichever of these is easiest. Your car and price stay the same.";
            case "age" -> "Someone aged 21 or older can be the main driver instead. The price stays the same.";
            case "history" -> "There is a note on your account. Our team can sort it out with you by phone.";
            default -> "Add a card that can take a €300 hold, or call us and we will help.";
        };
    }

    /** The buttons the UI offers for the first failed check. */
    private static List<Fix> fixesFor(Check failed) {
        Fix upload = new Fix("upload_license", "Upload your renewed license",
                "A photo of the new card or the paper extension works. Takes about 2 minutes.", "Upload photo");
        Fix changeDriver = new Fix("change_driver", "Let someone else drive",
                "Swap the main driver to another person aged 21+. The price stays the same.", "Change driver");
        Fix call = new Fix("call", "Talk to a person",
                "Our team can check it by phone, every day 6:00–23:00.", "Call +49 69 5550 0199");
        return switch (failed.id()) {
            case "license" -> List.of(upload, changeDriver, call);
            case "age" -> List.of(changeDriver, call);
            default -> List.of(call);
        };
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

    /** The staff view runs the same chain, for a one-day trip starting now. */
    private static Customer toCustomer(CustomerRecord c) {
        LocalDateTime now = LocalDateTime.now();
        List<Check> results = EligibilityChain.runAll(new EligibilityContext(c.dateOfBirth(),
                YearMonth.parse(c.licenseExpiry()), now, now.plusDays(1), c.blocked(), c.blockReason(), c.cardOnFile()));
        Checks checks = new Checks(summary(results, "license"), summary(results, "age"), summary(results, "history"),
                summary(results, "payment"));
        return new Customer(c.id(), c.firstName() + " " + c.lastName(), c.tier(), c.since(), c.rentals(), checks,
                resultOf(c, results), c.blockReason(), List.of());
    }

    /** The staff list's overall result. Extracted from a nested ternary (SonarQube rule S3358). */
    private static String resultOf(CustomerRecord c, List<Check> results) {
        if (c.blocked()) {
            return "blocked";
        }
        return EligibilityChain.isEligible(results) ? "eligible" : "review";
    }

    private static CustomerCheck summary(List<Check> results, String id) {
        Check check = results.stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
        return new CustomerCheck(check.status(), check.detail());
    }
}
