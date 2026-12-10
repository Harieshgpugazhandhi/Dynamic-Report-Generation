package com.waypoint.reportbuilder.entity;

import jakarta.persistence.*;
import java.io.Serializable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
@Embeddable
public class TripTravellerId implements Serializable {
    @Column(name = "trip_id")
    private Long tripId;

    @Column(name = "employee_id")
    private Long employeeId;
}
