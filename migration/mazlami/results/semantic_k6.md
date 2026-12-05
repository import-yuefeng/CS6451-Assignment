# Candidate services: semantic coupling, k = 6

59 change events, 110 classes, 1197 coupled pairs.

Team size reduction (TSR) = 0.542 · Average domain redundancy (ADR) = 0.142 · coupling across services = 61.547

| # | Classes | Cohesion | Packages | Developers | Members |
|---|---|---|---|---|---|
| 1 | 30 | 0.635 | auth, booking, booking/state, catalog, customer, fleet, pricing | Jagruti731, Snehal Patil, Thomas L, TomZhu | AddonRateRule, Auth, AuthController, BaseRateRule, BookingController, BookingDtos, BookingFactory, BookingService, BookingState, CancelledState, CatalogDtos, ClosedState, CustomerController, FleetController, LengthRateRule, LoyaltyRateRule, OnewayRateRule, PickedUpState, PricingController, PricingDtos, PricingPipeline, PricingRule, PricingService, ReservedState, ReturnedState, RuleResult, SessionUser, StandardBookingFactory, TaxRateRule, YoungRateRule |
| 2 | 25 | 0.52 | auth, booking, catalog, customer, fleet, payment, payment/interceptor, pricing | Jagruti731, Snehal Patil, Thomas L, TomZhu | Account, AvailableVehicleCreator, ConcretePaymentDispatcher, CustomerRecord, D1AccountRepository, D1BookingAdapter, D1CatalogRepository, D1CustomerRepository, D1PaymentRepository, D1PricingRepository, D1VehicleRepository, FleetDtos, FleetService, IntakeVehicleCreator, PaymentContext, PaymentDispatcher, PaymentInterceptor, PaymentRecord, PaymentRepository, PaymentService, PricingRepository, SeasonRateRule, VehicleCreator, VehicleRecord, VehicleRepository |
| 3 | 5 | 0.362 | auth, booking, customer, pricing | TomZhu | BookingStage, BookingStatus, CheckStatus, LoyaltyTier, Role |
| 4 | 4 | 0.533 | customer/eligibility | Jagruti731 | EligibilityChain, EligibilityCheck, HistoryCheck, PaymentCheck |
| 5 | 3 | 0.133 | booking, booking/charges | Jagruti731, Snehal Patil | BookedRental, ReturnBill, ReturnCharges |
| 6 | 3 | 0.239 | payment, payment/provider | Jagruti731 | MockCardProvider, MockCardProviderAdapter, PaymentGateway |

Left over, in pieces smaller than 3 classes (40): AccountRepository, AuthService, ApiException, GlobalExceptionHandler, CatalogService, VehicleClassRecord, PricingContext, TripRules, AgeCheck, ApiError, AuditLogInterceptor, AuthDtos, BookingRecord, BookingRepository, CatalogController, CatalogRepository, ChargeDecorator, ChargeLimitInterceptor, ClassId, CustomerDtos, CustomerRepository, CustomerService, D1Client, DamageCharge, EligibilityContext, FailureAdvice, Fixes, FreeUnit, GatewayResponse, LateReturnCharge, LicenseCheck, Money, PaymentKind, PricingRuleRecord, RefuelCharge, RentalApplication, Row, TaxOnCharges, VehicleStatus, WebConfig
