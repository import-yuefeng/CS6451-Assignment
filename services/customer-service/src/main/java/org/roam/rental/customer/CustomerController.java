package org.roam.rental.customer;

import org.roam.rental.auth.Auth;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.customer.CustomerDtos.Customer;
import org.roam.rental.customer.CustomerDtos.CustomersResponse;
import org.roam.rental.customer.CustomerDtos.EligibilityRequest;
import org.roam.rental.customer.CustomerDtos.EligibilityResponse;
import org.roam.rental.customer.CustomerDtos.LicenseUploadResponse;
import org.roam.rental.customer.CustomerDtos.UnblockRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class CustomerController {

    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    /** Used by the booking service over REST, with the caller's gateway headers passed on. */
    @GetMapping("/customers/{id}")
    public CustomerRecord profile(@PathVariable String id, HttpServletRequest request) {
        return customers.profile(id, Auth.requireSignedIn(request));
    }

    @PostMapping("/eligibility")
    public EligibilityResponse checkEligibility(@Valid @RequestBody EligibilityRequest body, HttpServletRequest request) {
        SessionUser user = Auth.requireCustomer(request);
        return customers.checkEligibility(body.driver(), body.trip(), user);
    }

    @PostMapping(path = "/licenses", consumes = "multipart/form-data")
    public LicenseUploadResponse uploadLicense(@RequestParam(required = false) MultipartFile file,
                                               @RequestParam(required = false) String licenseNumber,
                                               HttpServletRequest request) {
        SessionUser user = Auth.requireCustomer(request);
        return customers.uploadLicense(file, licenseNumber, user);
    }

    @GetMapping("/staff/customers")
    public CustomersResponse list(@RequestParam(required = false) String search,
                                  @RequestParam(required = false) String cursor,
                                  @RequestParam(required = false) Integer limit,
                                  HttpServletRequest request) {
        Auth.requireStaff(request);
        return customers.list(search, cursor, limit);
    }

    @PostMapping("/staff/customers/{id}/unblock")
    public Customer unblock(@PathVariable String id, @RequestBody UnblockRequest body, HttpServletRequest request) {
        SessionUser manager = Auth.requireManager(request);
        return customers.unblock(id, body.note(), manager);
    }
}
