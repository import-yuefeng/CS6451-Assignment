package org.roam.rental.auth;

import java.util.List;

import org.roam.rental.auth.AuthDtos.Me.Card;
import org.roam.rental.customer.CustomerDtos.Driver;
import org.roam.rental.pricing.LoyaltyTier;

public record Account(String id, String email, String password, Role role, String firstName, String lastName,
                      LoyaltyTier tier, Driver driver, List<Card> cards, List<String> branches) {}
