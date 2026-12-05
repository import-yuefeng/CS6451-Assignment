# Candidate services: logical, contributor, semantic coupling, k = 6

59 change events, 110 classes, 3272 coupled pairs.

Team size reduction (TSR) = 0.5 · Average domain redundancy (ADR) = 0.154 · coupling across services = 786.443

| # | Classes | Cohesion | Packages | Developers | Members |
|---|---|---|---|---|---|
| 1 | 54 | 0.664 | auth, booking, catalog, common, customer, payment, pricing | Jagruti731, Snehal Patil, TomZhu | Account, AccountRepository, AddonRateRule, Auth, AuthController, AuthDtos, AuthService, BaseRateRule, BookingController, BookingDtos, BookingRepository, BookingService, BookingStage, BookingStatus, CatalogController, CatalogDtos, CatalogRepository, CheckStatus, ClassId, CustomerController, CustomerDtos, CustomerRecord, CustomerRepository, CustomerService, D1AccountRepository, D1CatalogRepository, D1Client, D1CustomerRepository, D1PaymentRepository, D1PricingRepository, LengthRateRule, LoyaltyRateRule, LoyaltyTier, OnewayRateRule, PaymentKind, PaymentRecord, PaymentRepository, PaymentService, PricingContext, PricingController, PricingDtos, PricingPipeline, PricingRepository, PricingRule, PricingRuleRecord, PricingService, Role, RuleResult, SeasonRateRule, SessionUser, StandardBookingFactory, TaxRateRule, VehicleClassRecord, YoungRateRule |
| 2 | 19 | 0.425 | customer/eligibility, payment, payment/interceptor, payment/provider | Jagruti731 | AgeCheck, AuditLogInterceptor, ChargeLimitInterceptor, ConcretePaymentDispatcher, EligibilityChain, EligibilityCheck, EligibilityContext, FailureAdvice, Fixes, GatewayResponse, HistoryCheck, LicenseCheck, MockCardProvider, MockCardProviderAdapter, PaymentCheck, PaymentContext, PaymentDispatcher, PaymentGateway, PaymentInterceptor |
| 3 | 10 | 0.25 | fleet | Snehal Patil, Thomas L, TomZhu | AvailableVehicleCreator, D1VehicleRepository, FleetController, FleetDtos, FleetService, IntakeVehicleCreator, VehicleCreator, VehicleRecord, VehicleRepository, VehicleStatus |
| 4 | 10 | 0.319 | booking, booking/charges | Jagruti731, Snehal Patil, TomZhu | BookedRental, BookingRecord, ChargeDecorator, D1BookingAdapter, DamageCharge, LateReturnCharge, RefuelCharge, ReturnBill, ReturnCharges, TaxOnCharges |
| 5 | 8 | 0.156 | booking, booking/state | Jagruti731 | BookingFactory, BookingState, CancelledState, ClosedState, FreeUnit, PickedUpState, ReservedState, ReturnedState |
| 6 | 3 | 0.029 | common | TomZhu | ApiError, ApiException, GlobalExceptionHandler |

Left over, in pieces smaller than 3 classes (6): CatalogService, Money, RentalApplication, Row, TripRules, WebConfig
