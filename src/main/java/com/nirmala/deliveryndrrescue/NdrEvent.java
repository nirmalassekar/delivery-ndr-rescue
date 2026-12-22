
package com.nirmala.deliveryndrrescue;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ndr_events")
public class NdrEvent {

    @Id
    @Column(name = "ndr_id", nullable = false, unique = true)
    private String ndrId;

    @Column(name = "awb")
    private String awb;

    @Column(name = "brand")
    private String brand;

    @Column(name = "reason_code")
    private String reasonCode;

    @Column(name = "courier_remark", length = 1000)
    private String courierRemark;

    @Column(name = "attempt_no")
    private Integer attemptNo;

    @Column(name = "attempted_at")
    private String attemptedAt;

    @Column(name = "payment_mode")
    private String paymentMode;

    @Column(name = "cod_amount")
    private Double codAmount;

    public NdrEvent() {
    }

    public String getNdrId() {
        return ndrId;
    }

    public void setNdrId(String ndrId) {
        this.ndrId = ndrId;
    }

    public String getAwb() {
        return awb;
    }

    public void setAwb(String awb) {
        this.awb = awb;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public void setReasonCode(String reasonCode) {
        this.reasonCode = reasonCode;
    }

    public String getCourierRemark() {
        return courierRemark;
    }

    public void setCourierRemark(String courierRemark) {
        this.courierRemark = courierRemark;
    }

    public Integer getAttemptNo() {
        return attemptNo;
    }

    public void setAttemptNo(Integer attemptNo) {
        this.attemptNo = attemptNo;
    }

    public String getAttemptedAt() {
        return attemptedAt;
    }

    public void setAttemptedAt(String attemptedAt) {
        this.attemptedAt = attemptedAt;
    }

    public String getPaymentMode() {
        return paymentMode;
    }

    public void setPaymentMode(String paymentMode) {
        this.paymentMode = paymentMode;
    }

    public Double getCodAmount() {
        return codAmount;
    }

    public void setCodAmount(Double codAmount) {
        this.codAmount = codAmount;
    }
}
