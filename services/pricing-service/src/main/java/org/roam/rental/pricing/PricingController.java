package org.roam.rental.pricing;

import java.util.List;

import org.roam.rental.auth.Auth;
import org.roam.rental.auth.SessionUser;
import org.roam.rental.common.ApiException;
import org.roam.rental.pricing.PricingDtos.PricingPlugin;
import org.roam.rental.pricing.PricingDtos.PublishPluginsRequest;
import org.roam.rental.pricing.PricingDtos.Quote;
import org.roam.rental.pricing.PricingDtos.QuoteRequest;
import org.roam.rental.pricing.PricingDtos.SeasonBand;
import org.roam.rental.pricing.PricingDtos.SeasonBandsRequest;
import org.roam.rental.pricing.PricingDtos.SimulateRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class PricingController {

    private final PricingService pricing;

    public PricingController(PricingService pricing) {
        this.pricing = pricing;
    }

    // /api/quotes
    @PostMapping("/quotes")
    public Quote quote(@Valid @RequestBody QuoteRequest body, HttpServletRequest request) {
        SessionUser user = Auth.currentUser(request);
        return pricing.quote(body, user);
    }

    /**
     * A quote handed out earlier, for the booking service: it compares it with a fresh one before reserving
     * (409 price_changed when the total moved). 404 when the id is unknown or older than two hours.
     * In the monolith BookingService called {@code PricingService.findQuote} directly.
     */
    @GetMapping("/quotes/{id}")
    public Quote findQuote(@PathVariable String id) {
        Quote quote = pricing.findQuote(id);
        if (quote == null) {
            throw ApiException.notFound("Quote " + id);
        }
        return quote;
    }

    @GetMapping("/staff/pricing/plugins")
    public List<PricingPlugin> plugins(HttpServletRequest request) {
        Auth.requireStaff(request);
        return pricing.plugins();
    }

    @PutMapping("/staff/pricing/plugins")
    public List<PricingPlugin> publishPlugins(@Valid @RequestBody PublishPluginsRequest body, HttpServletRequest request) {
        Auth.requireManager(request);
        return pricing.publishPlugins(body.plugins());
    }

    @GetMapping("/staff/pricing/plugins/season/bands")
    public List<SeasonBand> seasonBands(HttpServletRequest request) {
        Auth.requireStaff(request);
        return pricing.seasonBands();
    }

    @PutMapping("/staff/pricing/plugins/season/bands")
    public List<SeasonBand> replaceSeasonBands(@Valid @RequestBody SeasonBandsRequest body, HttpServletRequest request) {
        Auth.requireManager(request);
        return pricing.replaceSeasonBands(body.bands());
    }

    @PostMapping("/staff/pricing/simulate")
    public Quote simulate(@Valid @RequestBody SimulateRequest body, HttpServletRequest request) {
        Auth.requireStaff(request);
        return pricing.simulate(body);
    }
}
