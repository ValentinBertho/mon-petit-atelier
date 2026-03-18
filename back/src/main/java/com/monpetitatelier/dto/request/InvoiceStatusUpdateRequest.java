package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.PaymentMethod;
import lombok.Data;

import java.time.LocalDate;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvoiceStatusUpdateRequest {

    private PaymentMethod paymentMethod;

    private LocalDate paymentDate;
}
