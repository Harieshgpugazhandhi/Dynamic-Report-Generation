package com.waypoint.reportbuilder.registry;

import com.waypoint.reportbuilder.domain.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class ReportColumnRegistry {
    private static final Set<BookingCategory> ALL = Set.copyOf(EnumSet.allOf(BookingCategory.class));
    private static final Set<UserRole> REPORT_ROLES = Set.of(UserRole.TRAVEL_ADMIN, UserRole.FINANCE,
            UserRole.INTERNAL_OPS);
    private static final Set<UserRole> TRAVEL_SENSITIVE_ROLES = Set.of(UserRole.TRAVEL_ADMIN, UserRole.INTERNAL_OPS);
    private final Map<String, ReportColumn> columns;

    public ReportColumnRegistry() {
        Map<String, ReportColumn> c = new LinkedHashMap<>();
        add(c, "account_code", "Account code", "string", ALL, true, false, REPORT_ROLES, "MAX(b.account_code)",
                "string_agg(DISTINCT b.account_code, ', ' ORDER BY b.account_code)", "b.account_code");
        add(c, "account_name", "Account name", "string", ALL, true, false, REPORT_ROLES, "MAX(b.account_name)",
                "string_agg(DISTINCT b.account_name, ', ' ORDER BY b.account_name)", "b.account_name");
        add(c, "trip_start_date", "Trip start date", "date", ALL, true, false, REPORT_ROLES, "MIN(b.trip_start_date)",
                "MIN(b.trip_start_date)", "b.trip_start_date");
        add(c, "trip_end_date", "Trip end date", "date", ALL, true, false, REPORT_ROLES, "MAX(b.trip_end_date)",
                "MAX(b.trip_end_date)", "b.trip_end_date");
        add(c, "trip_code", "Trip code", "string", ALL, true, false, REPORT_ROLES, "MAX(b.trip_code)",
                "string_agg(DISTINCT b.trip_code, ', ' ORDER BY b.trip_code)", "b.trip_code");
        add(c, "trip_id", "Trip ID(s)", "string", ALL, true, false, REPORT_ROLES, "MAX(b.trip_id::text)",
                "string_agg(DISTINCT b.trip_id::text, ', ' ORDER BY b.trip_id::text)", "b.trip_id::text");
        add(c, "employee_code", "Employee code", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.employee_code, ', ' ORDER BY b.employee_code)", "MAX(b.employee_code)",
                "b.employee_code");
        add(c, "employee_name", "Employee name", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.employee_name, ', ' ORDER BY b.employee_name)", "MAX(b.employee_name)",
                "b.employee_name");
        add(c, "employee_email", "Employee email", "string", ALL, true, true, TRAVEL_SENSITIVE_ROLES,
                "string_agg(DISTINCT b.employee_email, ', ' ORDER BY b.employee_email)", "MAX(b.employee_email)",
                "b.employee_email");
        add(c, "phone", "Phone number", "string", ALL, true, true, TRAVEL_SENSITIVE_ROLES,
                "string_agg(DISTINCT b.employee_phone, ', ' ORDER BY b.employee_phone)", "MAX(b.employee_phone)",
                "b.employee_phone");
        add(c, "passport_number", "Passport number", "string", ALL, true, true, TRAVEL_SENSITIVE_ROLES,
                "string_agg(DISTINCT b.employee_passport, ', ' ORDER BY b.employee_passport)",
                "MAX(b.employee_passport)", "b.employee_passport");
        add(c, "department", "Department", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.department_name, ', ' ORDER BY b.department_name)", "MAX(b.department_name)",
                "b.department_name");
        add(c, "cost_centre_code", "Cost centre code", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.cost_centre_code, ', ' ORDER BY b.cost_centre_code)", "MAX(b.cost_centre_code)",
                "b.cost_centre_code");
        add(c, "cost_centre", "Cost centre", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.cost_centre_name, ', ' ORDER BY b.cost_centre_name)", "MAX(b.cost_centre_name)",
                "b.cost_centre_name");
        add(c, "booking_category", "Booking category", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.booking_category, ', ' ORDER BY b.booking_category)",
                "string_agg(DISTINCT b.booking_category, ', ' ORDER BY b.booking_category)", "b.booking_category");
        add(c, "booking_id", "Booking ID(s)", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.booking_id::text, ', ' ORDER BY b.booking_id::text)",
                "string_agg(DISTINCT b.booking_id::text, ', ' ORDER BY b.booking_id::text)", "b.booking_id::text");
        add(c, "booking_date", "Booking date", "date", ALL, true, false, REPORT_ROLES,
                "MIN((b.booked_at AT TIME ZONE :displayTimeZone)::date)",
                "MAX((b.booked_at AT TIME ZONE :displayTimeZone)::date)",
                "(b.booked_at AT TIME ZONE :displayTimeZone)::date");
        add(c, "travel_date", "Travel date", "date", ALL, true, false, REPORT_ROLES,
                "MIN(COALESCE((b.travel_instant AT TIME ZONE :displayTimeZone)::date, b.travel_date))",
                "MAX(COALESCE((b.travel_instant AT TIME ZONE :displayTimeZone)::date, b.travel_date))",
                "COALESCE((b.travel_instant AT TIME ZONE :displayTimeZone)::date, b.travel_date)");
        add(c, "booking_status", "Booking status", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.booking_status, ', ' ORDER BY b.booking_status)",
                "string_agg(DISTINCT b.booking_status, ', ' ORDER BY b.booking_status)", "b.booking_status");
        add(c, "trip_status", "Trip status", "string", ALL, true, false, REPORT_ROLES, "MAX(b.trip_status)",
                "string_agg(DISTINCT b.trip_status, ', ' ORDER BY b.trip_status)", "b.trip_status");
        add(c, "trip_type", "Trip type", "string", ALL, true, false, REPORT_ROLES, "MAX(b.trip_type)",
                "string_agg(DISTINCT b.trip_type, ', ' ORDER BY b.trip_type)", "b.trip_type");
        add(c, "purpose", "Trip purpose", "string", ALL, true, false, REPORT_ROLES, "MAX(b.purpose)",
                "string_agg(DISTINCT b.purpose, ', ' ORDER BY b.purpose)", "b.purpose");
        add(c, "trip_travellers", "Trip travellers", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.trip_travellers, '; ' ORDER BY b.trip_travellers)",
                "string_agg(DISTINCT b.trip_travellers, '; ' ORDER BY b.trip_travellers)", "b.trip_travellers");
        add(c, "origin", "Origin", "string", Set.of(BookingCategory.FLIGHT), true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.origin, ', ' ORDER BY b.origin)",
                "string_agg(DISTINCT b.origin, ', ' ORDER BY b.origin)", "b.origin");
        add(c, "destination", "Destination", "string", Set.of(BookingCategory.FLIGHT), true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.destination, ', ' ORDER BY b.destination)",
                "string_agg(DISTINCT b.destination, ', ' ORDER BY b.destination)", "b.destination");
        add(c, "city", "City", "string", Set.of(BookingCategory.HOTEL, BookingCategory.CAB), true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.city, ', ' ORDER BY b.city)",
                "string_agg(DISTINCT b.city, ', ' ORDER BY b.city)", "b.city");
        add(c, "supplier", "Supplier / provider", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.supplier, ', ' ORDER BY b.supplier)",
                "string_agg(DISTINCT b.supplier, ', ' ORDER BY b.supplier)", "b.supplier");
        add(c, "reference_number", "Booking reference", "string", Set.of(BookingCategory.FLIGHT), true, false,
                REPORT_ROLES, "string_agg(DISTINCT b.reference_number, ', ' ORDER BY b.reference_number)",
                "string_agg(DISTINCT b.reference_number, ', ' ORDER BY b.reference_number)", "b.reference_number");
        add(c, "flight_number", "Flight number", "string", Set.of(BookingCategory.FLIGHT), true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.flight_number, ', ' ORDER BY b.flight_number)",
                "string_agg(DISTINCT b.flight_number, ', ' ORDER BY b.flight_number)", "b.flight_number");
        add(c, "base_fare", "Base fare (INR)", "decimal", Set.of(BookingCategory.FLIGHT), true, false, REPORT_ROLES,
                "SUM(b.base_fare)", "SUM(b.base_fare)", "b.base_fare");
        add(c, "convenience_fee", "Convenience fee (INR)", "decimal", Set.of(BookingCategory.FLIGHT), true, false,
                REPORT_ROLES, "SUM(b.convenience_fee)", "SUM(b.convenience_fee)", "b.convenience_fee");
        add(c, "cabin_class", "Cabin class", "string", Set.of(BookingCategory.FLIGHT), true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.cabin_class, ', ' ORDER BY b.cabin_class)",
                "string_agg(DISTINCT b.cabin_class, ', ' ORDER BY b.cabin_class)", "b.cabin_class");
        add(c, "fare_type", "Fare type", "string", Set.of(BookingCategory.FLIGHT), true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.fare_type, ', ' ORDER BY b.fare_type)",
                "string_agg(DISTINCT b.fare_type, ', ' ORDER BY b.fare_type)", "b.fare_type");
        add(c, "room_type", "Hotel room type", "string", Set.of(BookingCategory.HOTEL), true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.room_type, ', ' ORDER BY b.room_type)",
                "string_agg(DISTINCT b.room_type, ', ' ORDER BY b.room_type)", "b.room_type");
        add(c, "room_count", "Hotel room count", "number", Set.of(BookingCategory.HOTEL), true, false, REPORT_ROLES,
                "SUM(b.room_count)", "SUM(b.room_count)", "b.room_count");
        add(c, "hotel_nights", "Hotel nights", "number", Set.of(BookingCategory.HOTEL), true, false, REPORT_ROLES,
                "SUM(b.hotel_nights)", "SUM(b.hotel_nights)", "b.hotel_nights");
        add(c, "distance_km", "Distance (km)", "decimal", Set.of(BookingCategory.CAB), true, false, REPORT_ROLES,
                "SUM(b.distance_km)", "SUM(b.distance_km)", "b.distance_km");
        add(c, "invoice_number", "Invoice number", "string", ALL, true, false, REPORT_ROLES,
                "string_agg(DISTINCT b.invoice_number, ', ' ORDER BY b.invoice_number)",
                "string_agg(DISTINCT b.invoice_number, ', ' ORDER BY b.invoice_number)", "b.invoice_number");
        add(c, "base_amount", "Base amount (INR)", "decimal", ALL, true, false, REPORT_ROLES, "SUM(b.base_amount)",
                "SUM(b.base_amount)", "b.base_amount");
        add(c, "taxes", "Taxes (INR)", "decimal", ALL, true, false, REPORT_ROLES, "SUM(b.taxes)", "SUM(b.taxes)",
                "b.taxes");
        add(c, "total_amount", "Total amount (INR)", "decimal", ALL, true, false, REPORT_ROLES, "SUM(b.total_amount)",
                "SUM(b.total_amount)", "b.total_amount");
        add(c, "refund_amount", "Refund amount (INR)", "decimal", ALL, true, false, REPORT_ROLES,
                "SUM(b.refund_amount)", "SUM(b.refund_amount)", "b.refund_amount");
        add(c, "booking_count", "Booking count", "number", ALL, true, false, REPORT_ROLES,
                "COUNT(DISTINCT (b.booking_category, b.booking_id))",
                "COUNT(DISTINCT (b.booking_category, b.booking_id))", "1");
        columns = Collections.unmodifiableMap(c);
    }

    private static void add(Map<String, ReportColumn> target, String id, String label, String type,
            Set<BookingCategory> categories, boolean sortable, boolean sensitive, Set<UserRole> roles, String tripExpr,
            String employeeExpr, String bookingExpr) {
        target.put(id,
                new ReportColumn(id, label, type, categories, sortable, sensitive, roles, Map.of(ReportType.TRIP_WISE,
                        tripExpr, ReportType.EMPLOYEE_WISE, employeeExpr, ReportType.BOOKING_WISE, bookingExpr)));
    }

    public Optional<ReportColumn> find(String id) {
        return Optional.ofNullable(columns.get(id));
    }

    public Collection<ReportColumn> all() {
        return columns.values();
    }

    public ReportMetadata metadata(UserRole role) {
        return metadata(role, List.of(ReportRequest.DEFAULT_CURRENCY));
    }

    public ReportMetadata metadata(UserRole role, List<String> currencies) {
        List<ReportMetadata.ReportTypeMetadata> types = Arrays.stream(ReportType.values())
                .map(type -> new ReportMetadata.ReportTypeMetadata(type, label(type), ALL, columns.values().stream()
                        .filter(c -> c.allowedRoles().contains(role)).map(c -> new ReportMetadata.ColumnMetadata(c.id(),
                                c.label(), c.dataType(), c.sortable(), c.sensitive(), c.categories()))
                        .toList()))
                .toList();
        List<ReportMetadata.FilterMetadata> filters = List.of(
                new ReportMetadata.FilterMetadata("dateRange", "date-range", "Booking date or travel date"),
                new ReportMetadata.FilterMetadata("accountIds", "array<number>", "Account(s) (operations only)"),
                new ReportMetadata.FilterMetadata("departmentIds", "array<number>", "Department"),
                new ReportMetadata.FilterMetadata("costCentreIds", "array<number>", "Cost centre"),
                new ReportMetadata.FilterMetadata("employeeIds", "array<number>", "Employee"),
                new ReportMetadata.FilterMetadata("bookingStatuses", "array<string>", "Booking status"),
                new ReportMetadata.FilterMetadata("tripStatuses", "array<string>", "Trip status"),
                new ReportMetadata.FilterMetadata("tripTypes", "array<string>", "Trip type"),
                new ReportMetadata.FilterMetadata("timeZone", "iana-zone", "Display time zone for instants"),
                new ReportMetadata.FilterMetadata("currency", "iso-4217", "Display currency converted from INR"));
        return new ReportMetadata(types, filters, new ReportMetadata.DisplayMetadata(ReportRequest.DEFAULT_TIME_ZONE,
                ReportRequest.DEFAULT_CURRENCY, List.copyOf(currencies)));
    }

    private String label(ReportType type) {
        return switch (type) {
            case TRIP_WISE -> "Trip-wise";
            case EMPLOYEE_WISE -> "Employee-wise";
            case BOOKING_WISE -> "Booking-wise";
        };
    }
}
