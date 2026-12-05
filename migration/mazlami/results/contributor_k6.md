# Candidate services: contributor coupling, k = 6

59 change events, 110 classes, 2992 coupled pairs.

Team size reduction (TSR) = 0.417 · Average domain redundancy (ADR) = 0.216 · coupling across services = 614.407

| # | Classes | Cohesion | Packages | Developers | Members |
|---|---|---|---|---|---|
| 1 | 48 | 0.758 | (root), auth, booking, catalog, common, customer, pricing | TomZhu | Account, AccountRepository, AddonRateRule, ApiError, ApiException, Auth, AuthController, AuthDtos, AuthService, BaseRateRule, BookingDtos, BookingStage, BookingStatus, CatalogController, CatalogDtos, CatalogRepository, CheckStatus, ClassId, CustomerController, CustomerDtos, CustomerRecord, D1AccountRepository, D1CatalogRepository, D1Client, D1PricingRepository, GlobalExceptionHandler, LengthRateRule, LoyaltyRateRule, LoyaltyTier, Money, OnewayRateRule, PricingContext, PricingController, PricingDtos, PricingPipeline, PricingRepository, PricingRule, PricingRuleRecord, RentalApplication, Role, Row, RuleResult, SeasonRateRule, SessionUser, TaxRateRule, VehicleClassRecord, WebConfig, YoungRateRule |
| 2 | 28 | 0.686 | booking, booking/state, catalog, customer/eligibility, payment, payment/interceptor, payment/provider | Jagruti731 | AgeCheck, AuditLogInterceptor, BookingFactory, BookingState, CancelledState, ChargeLimitInterceptor, ClosedState, ConcretePaymentDispatcher, EligibilityChain, EligibilityCheck, EligibilityContext, FailureAdvice, Fixes, FreeUnit, GatewayResponse, HistoryCheck, LicenseCheck, MockCardProvider, MockCardProviderAdapter, PaymentCheck, PaymentContext, PaymentDispatcher, PaymentGateway, PaymentInterceptor, PickedUpState, ReservedState, ReturnedState, TripRules |
| 3 | 13 | 0.116 | booking, catalog, customer, payment, pricing | Jagruti731, Snehal Patil, TomZhu | BookingRepository, BookingService, CatalogService, CustomerRepository, CustomerService, D1CustomerRepository, D1PaymentRepository, PaymentRecord, PaymentRepository, PaymentService, PricingService, ReturnCharges, StandardBookingFactory |
| 4 | 9 | 0.444 | booking, booking/charges, payment | Snehal Patil | BookedRental, ChargeDecorator, D1BookingAdapter, DamageCharge, LateReturnCharge, PaymentKind, RefuelCharge, ReturnBill, TaxOnCharges |
| 5 | 9 | 0.09 | booking, fleet | Snehal Patil, Thomas L, TomZhu | BookingController, BookingRecord, D1VehicleRepository, FleetController, FleetDtos, FleetService, VehicleRecord, VehicleRepository, VehicleStatus |
| 6 | 3 | 0.231 | fleet | Thomas L | AvailableVehicleCreator, IntakeVehicleCreator, VehicleCreator |
