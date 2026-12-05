package org.roam.rental.customer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.roam.rental.auth.Account;
import org.roam.rental.auth.AccountRepository;
import org.roam.rental.auth.Role;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.catalog.CatalogDtos.TripQuery;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.Customer;
import org.roam.rental.customer.CustomerDtos.Customer.AuditEntry;
import org.roam.rental.customer.CustomerDtos.Customer.Checks;
import org.roam.rental.customer.CustomerDtos.Customer.CustomerCheck;
import org.roam.rental.customer.CustomerDtos.CustomersResponse;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse.Check;
import org.roam.rental.customer.eligibility.EligibilityChain;
import org.roam.rental.customer.eligibility.EligibilityContext;
import org.roam.rental.customer.eligibility.FailureAdvice;
import org.roam.rental.customer.CustomerDtos.LicenseUploadResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** The customer subsystem: the four eligibility checks (age, license, rental history, payment card) and the staff view of customers. */
@Service
public class CustomerService {

    /** Staff list page sizes (API §4). */
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 200;

    /** License uploads (API: POST /licenses): photo or PDF, at most 10 MB. */
    private static final Set<String> LICENSE_TYPES =
            Set.of("image/jpeg", "image/png", "image/heic", "image/webp", "application/pdf");
    private static final long MAX_LICENSE_BYTES = 10L * 1024 * 1024;

    private final CustomerRepository repository;
    private final AccountRepository accounts;

    public CustomerService(CustomerRepository repository, AccountRepository accounts) {
        this.repository = repository;
        this.accounts = accounts;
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
     * The failed check supplies its own advice (Replace Conditional with Polymorphism: no switch on the check id).
     */
    /**
     * One customer's record, for the booking service (it used to call the repository directly). Staff can read
     * any customer; a customer only their own record. 403 for someone else's, 404 when there is no such customer.
     */
    public CustomerRecord profile(String customerId, SessionUser caller) {
        if (caller.role() == Role.CUSTOMER && !caller.id().equals(customerId)) {
            throw ApiException.forbidden("You can only see your own details.");
        }
        CustomerRecord customer = repository.findById(customerId);
        if (customer == null) {
            throw ApiException.notFound("Customer");
        }
        return customer;
    }

    public EligibilityResponse checkEligibility(Driver driver, TripQuery trip, SessionUser user) {
        CustomerRecord customer = user == null ? null : repository.findById(user.id());
        List<Check> checks = EligibilityChain.runAll(contextFor(driver, trip, customer));
        if (EligibilityChain.isEligible(checks)) {
            return EligibilityResponse.ok(checks);
        }
        Check failed = checks.stream().filter(c -> c.status() == CheckStatus.FAIL).findFirst().orElseThrow();
        FailureAdvice advice = EligibilityChain.adviceFor(failed);
        return new EligibilityResponse(false, checks, trip.from().minusHours(24), advice.headline(),
                advice.explanation(), advice.fixes());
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

    /**
     * Upload a renewed license photo or PDF (API: POST /licenses).
     * Pre: {@code file} is present, a JPG, PNG, HEIC, WebP or PDF, and at most 10 MB; otherwise 422 with field
     * {@code file}. Post: answers "verified" with the license number sent (or the sample one).
     */
    // TODO: store the file and update the driver profile; the license data returned is still a sample.
    public LicenseUploadResponse uploadLicense(MultipartFile file, String licenseNumber, SessionUser user) {
        if (file == null || file.isEmpty()) {
            throw ApiException.invalid("Choose a photo or PDF of your license.", Map.of("file", "Add a file."));
        }
        if (!LICENSE_TYPES.contains(file.getContentType())) {
            throw ApiException.invalid("That file type isn’t supported.", Map.of("file", "Use a JPG, PNG, HEIC or PDF."));
        }
        if (file.getSize() > MAX_LICENSE_BYTES) {
            throw ApiException.invalid("That file is too large.", Map.of("file", "Use a file of 10 MB or less."));
        }
        String number = licenseNumber == null || licenseNumber.isBlank() ? "B072RX49104" : licenseNumber.trim();
        return new LicenseUploadResponse("verified", number, "Germany", "2036-10");
    }

    /**
     * Staff list with each customer's four check results. {@code search} matches the name, ignoring case.
     * Cursor paging (API §4): the cursor is the offset of the next page, and nextCursor is null on the last page.
     * Pre: limit is null or 1–200; cursor is null or a nextCursor from an earlier page.
     * Post: at most limit customers (default 25); total counts every customer matching the search.
     */
    public CustomersResponse list(String search, String cursor, Integer limit) {
        int size = limit == null ? DEFAULT_PAGE_SIZE : limit;
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw ApiException.invalid("Page size must be between 1 and 200.", Map.of("limit", "Use a number from 1 to 200."));
        }
        List<CustomerRecord> matching = repository.findAll().stream().filter(c -> nameMatches(c, search)).toList();
        int start = offset(cursor);
        int to = Math.min(start + size, matching.size());
        int from = Math.min(start, to);
        List<Customer> page = new ArrayList<>();
        for (CustomerRecord record : matching.subList(from, to)) {
            page.add(toCustomer(record));
        }
        String nextCursor = to < matching.size() ? String.valueOf(to) : null;
        return new CustomersResponse(page, nextCursor, matching.size());
    }

    private static boolean nameMatches(CustomerRecord c, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String name = (c.firstName() + " " + c.lastName()).toLowerCase(Locale.ROOT);
        return name.contains(search.trim().toLowerCase(Locale.ROOT));
    }

    /** The cursor is an offset we handed out; anything else is an old or edited link. */
    private static int offset(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return 0;
        }
        try {
            int offset = Integer.parseInt(cursor);
            if (offset >= 0) {
                return offset;
            }
        } catch (NumberFormatException e) {
            // not a number: answered below like a negative one
        }
        throw ApiException.invalid("That page link is out of date.", Map.of("cursor", "Start again from the first page."));
    }

    /**
     * Manager lifts a block (API: POST /staff/customers/{id}/unblock).
     * Pre: {@code note} has at least 10 characters (else 422 field note); the customer exists (else 404) and is
     * blocked (else 409 not_blocked).
     * Post: the block and its reason are removed in the database. The answer shows result "review", history
     * "warn · Block lifted" and an audit line with the manager's name; the old block reason stays visible.
     * The audit line is not stored yet (there is no audit table).
     */
    public Customer unblock(String customerId, String note, SessionUser manager) {
        if (note == null || note.trim().length() < 10) {
            throw ApiException.invalid("Add a note of at least 10 characters.",
                    Map.of("note", "Explain why the block is lifted."));
        }
        CustomerRecord customer = repository.findById(customerId);
        if (customer == null) {
            throw ApiException.notFound("Customer");
        }
        if (!customer.blocked()) {
            throw ApiException.conflict("not_blocked", "This customer is not blocked.");
        }
        repository.liftBlock(customerId);

        Customer lifted = toCustomer(withoutBlock(customer));
        Checks checks = new Checks(lifted.checks().license(), lifted.checks().age(),
                new CustomerCheck(CheckStatus.WARN, "Block lifted"), lifted.checks().payment());
        AuditEntry entry = new AuditEntry("Just now", managerName(manager), "Block lifted: " + note.trim());
        return new Customer(lifted.id(), lifted.name(), lifted.tier(), lifted.since(), lifted.rentals(), checks,
                "review", customer.blockReason(), List.of(entry));
    }

    private static CustomerRecord withoutBlock(CustomerRecord c) {
        return new CustomerRecord(c.id(), c.firstName(), c.lastName(), c.tier(), c.dateOfBirth(), c.phone(),
                c.licenseNumber(), c.licenseExpiry(), c.cardOnFile(), false, null, c.since(), c.rentals());
    }

    /** "Lena B." for the audit line, as in the API example. */
    private String managerName(SessionUser manager) {
        Account account = manager == null ? null : accounts.findById(manager.id());
        if (account == null || account.firstName() == null) {
            return "Manager";
        }
        String last = account.lastName();
        return last == null || last.isEmpty() ? account.firstName() : account.firstName() + " " + last.charAt(0) + ".";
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
