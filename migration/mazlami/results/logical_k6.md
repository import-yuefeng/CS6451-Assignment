# Candidate services: logical coupling, k = 6

59 change events, 110 classes, 168 coupled pairs.

Team size reduction (TSR) = 0.5 · Average domain redundancy (ADR) = 0.156 · coupling across services = 0.0

| # | Classes | Cohesion | Packages | Developers | Members |
|---|---|---|---|---|---|
| 1 | 10 | 1.0 | fleet | Snehal Patil, Thomas L, TomZhu | AvailableVehicleCreator, D1VehicleRepository, FleetController, FleetDtos, FleetService, IntakeVehicleCreator, VehicleCreator, VehicleRecord, VehicleRepository, VehicleStatus |
| 2 | 10 | 1.0 | booking, booking/charges | Jagruti731, Snehal Patil, TomZhu | BookedRental, BookingRecord, ChargeDecorator, D1BookingAdapter, DamageCharge, LateReturnCharge, RefuelCharge, ReturnBill, ReturnCharges, TaxOnCharges |
| 3 | 8 | 1.0 | customer/eligibility | Jagruti731 | AgeCheck, EligibilityChain, EligibilityCheck, FailureAdvice, Fixes, HistoryCheck, LicenseCheck, PaymentCheck |
| 4 | 8 | 1.0 | booking, payment | Jagruti731, Snehal Patil, TomZhu | BookingController, BookingService, D1PaymentRepository, PaymentKind, PaymentRecord, PaymentRepository, PaymentService, StandardBookingFactory |
| 5 | 7 | 1.0 | pricing | TomZhu | AddonRateRule, BaseRateRule, LengthRateRule, LoyaltyRateRule, SeasonRateRule, TaxRateRule, YoungRateRule |
| 6 | 4 | 1.0 | catalog, common | Jagruti731, TomZhu | CatalogRepository, CatalogService, D1CatalogRepository, D1Client |
| 7 | 4 | 1.0 | payment, payment/provider | Jagruti731 | GatewayResponse, MockCardProvider, MockCardProviderAdapter, PaymentGateway |
| 8 | 3 | 1.0 | pricing | Jagruti731, TomZhu | PricingContext, PricingRepository, PricingService |

Left over, in pieces smaller than 3 classes (56): AuditLogInterceptor, ChargeLimitInterceptor, ConcretePaymentDispatcher, PaymentDispatcher, CustomerRepository, D1CustomerRepository, PaymentContext, PaymentInterceptor, Account, AccountRepository, ApiError, ApiException, Auth, AuthController, AuthDtos, AuthService, BookingDtos, BookingFactory, BookingRepository, BookingStage, BookingState, BookingStatus, CancelledState, CatalogController, CatalogDtos, CheckStatus, ClassId, ClosedState, CustomerController, CustomerDtos, CustomerRecord, CustomerService, D1AccountRepository, D1PricingRepository, EligibilityContext, FreeUnit, GlobalExceptionHandler, LoyaltyTier, Money, OnewayRateRule, PickedUpState, PricingController, PricingDtos, PricingPipeline, PricingRule, PricingRuleRecord, RentalApplication, ReservedState, ReturnedState, Role, Row, RuleResult, SessionUser, TripRules, VehicleClassRecord, WebConfig
