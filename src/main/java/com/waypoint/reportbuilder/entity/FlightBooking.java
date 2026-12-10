package com.waypoint.reportbuilder.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "flight_bookings")
public class FlightBooking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id")
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "traveller_id")
    private Employee traveller;

    @Column(length = 20)
    private String pnr;

    @Column(name = "airline_code", length = 10)
    private String airlineCode;

    @Column(name = "airline_name", length = 120)
    private String airlineName;

    @Column(name = "flight_number", length = 20)
    private String flightNumber;

    @Column(length = 100)
    private String origin;

    @Column(length = 100)
    private String destination;

    @Column(name = "departure_at", nullable = false)
    private Instant departureAt;

    @Column(name = "arrival_at")
    private Instant arrivalAt;

    @Column(name = "cabin_class", length = 30)
    private String cabinClass;

    @Column(name = "fare_type", length = 30)
    private String fareType;

    @Column(name = "base_fare", precision = 14, scale = 2)
    private BigDecimal baseFare;

    @Column(precision = 14, scale = 2)
    private BigDecimal taxes;

    @Column(name = "convenience_fee", precision = 14, scale = 2)
    private BigDecimal convenienceFee;

    @Column(name = "total_amount", precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 30)
    private String status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rescheduled_from_id")
    private FlightBooking rescheduledFrom;

    @Column(name = "booked_at", nullable = false)
    private Instant bookedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "refund_amount", precision = 14, scale = 2)
    private BigDecimal refundAmount;
}
