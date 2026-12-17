package com.unify.onyak.domain.notifications.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

public record SosRequest(
        @DecimalMin("-90.0") @DecimalMax("90.0")
        Double locationLat,

        @DecimalMin("-180.0") @DecimalMax("180.0")
        Double locationLng
) {
    // 위도·경도는 함께 오거나 함께 비어야 한다 (한쪽만 있으면 지도에 찍을 수 없다)
    @JsonIgnore
    @AssertTrue(message = "위도와 경도는 함께 보내야 합니다.")
    public boolean isLocationPaired() {
        return (locationLat == null) == (locationLng == null);
    }
}
