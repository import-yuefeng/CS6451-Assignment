package org.roam.rental.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.roam.rental.auth.Account;
import org.roam.rental.auth.AccountRepository;
import org.roam.rental.common.ApiException;
import org.roam.rental.customer.CustomerDtos.LicenseUploadResponse;
import org.springframework.web.multipart.MultipartFile;

/** License upload checks the file before anything else (API: POST /licenses). */
class LicenseUploadTest {

    private final CustomerService service = new CustomerService(new CustomerRepository() {
        @Override
        public List<CustomerRecord> findAll() {
            return List.of();
        }

        @Override
        public CustomerRecord findById(String id) {
            return null;
        }

        @Override
        public void liftBlock(String id) {
            // not used here
        }
    }, new AccountRepository() {
        @Override
        public Account findById(String id) {
            return null;
        }

        @Override
        public Account findByEmail(String email) {
            return null;
        }
    });

    @Test
    void photoOfTheRightTypeAndSizeIsAccepted() {
        LicenseUploadResponse response = service.uploadLicense(file("image/jpeg", 2048), " B072RX49104 ", null);
        assertEquals("verified", response.status());
        assertEquals("B072RX49104", response.licenseNumber());
    }

    @Test
    void missingWrongTypeOrTooLargeFileIsRefused() {
        assertEquals("Choose a photo or PDF of your license.", refused(null));
        assertEquals("That file type isn’t supported.", refused(file("text/plain", 5)));
        assertEquals("That file is too large.", refused(file("application/pdf", 10L * 1024 * 1024 + 1)));
    }

    private String refused(MultipartFile file) {
        ApiException error = assertThrows(ApiException.class, () -> service.uploadLicense(file, "B072", null));
        assertEquals("file", error.fields().keySet().iterator().next());
        return error.getMessage();
    }

    /** Only what the service reads: the type, the size and whether it is empty. */
    private static MultipartFile file(String type, long size) {
        return new MultipartFile() {
            @Override public String getName() { return "file"; }
            @Override public String getOriginalFilename() { return "license"; }
            @Override public String getContentType() { return type; }
            @Override public boolean isEmpty() { return size == 0; }
            @Override public long getSize() { return size; }
            @Override public byte[] getBytes() { return new byte[0]; }
            @Override public java.io.InputStream getInputStream() { return java.io.InputStream.nullInputStream(); }
            @Override public void transferTo(java.io.File dest) { throw new UnsupportedOperationException(); }
        };
    }
}
