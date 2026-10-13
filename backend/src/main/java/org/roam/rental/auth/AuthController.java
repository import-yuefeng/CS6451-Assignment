package org.roam.rental.auth;

import org.roam.rental.auth.AuthDtos.LoginRequest;
import org.roam.rental.auth.AuthDtos.LoginResponse;
import org.roam.rental.auth.AuthDtos.Me;
import org.roam.rental.auth.AuthDtos.StaffMe;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        SessionUser user = auth.authenticate(body.email().trim(), body.password());
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(SessionUser.SESSION_KEY, user);

        System.out.println("/api/auth/login/, user: " + user);

        return new LoginResponse(user.role());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @GetMapping("/me")
    public Me me(HttpServletRequest request) {
        SessionUser user = Auth.requireCustomer(request);
        return auth.me(user);
    }

    @GetMapping("/staff/me")
    public StaffMe staffMe(HttpServletRequest request) {
        SessionUser user = Auth.requireStaff(request);
        return auth.staffMe(user);
    }
}
