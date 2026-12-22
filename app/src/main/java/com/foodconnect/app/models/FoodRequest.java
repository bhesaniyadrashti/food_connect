package com.foodconnect.app.models;

import com.foodconnect.app.utils.Constants;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

/**
 * Firestore model representing an individual food request in `foodRequests/{id}`
 * submitted by an NGO or Receiver for part or all of a food donation.
 */
public class FoodRequest {
    private String id;
    private String donationId;
    private String donationTitle;
    private String donorId;
    private String donorName;
    private String donorRole;
    private String requesterId;
    private String requesterName;
    private String requesterRole;
    private String requesterPhone;
    private String acceptedByUid;
    private String acceptedByRole;
    private String acceptedByName;
    private Timestamp acceptedAt;
    private int requestedQuantity;
    private int acceptedQuantity;
    private int completedQuantity;
    private String unit;
    private String message;
    private String pickupAddress;
    private Timestamp pickupDateTime;
    private String pickupSlotText;
    private String status;
    private String donorResponse;
    private Timestamp respondedAt;
    private Timestamp handedOverAt;
    private Timestamp completedAt;
    private boolean donorHandedOver;
    private boolean receiverConfirmed;
    private boolean donorRated;
    private boolean requesterRated;
    private Timestamp createdAt;
    private Timestamp updatedAt;
    private boolean demo;
    private String demoBatchId;

    public FoodRequest() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDonationId() {
        return donationId;
    }

    public void setDonationId(String donationId) {
        this.donationId = donationId;
    }

    public String getDonationTitle() {
        return donationTitle;
    }

    public void setDonationTitle(String donationTitle) {
        this.donationTitle = donationTitle;
    }

    public String getDonorId() {
        return donorId;
    }

    public void setDonorId(String donorId) {
        this.donorId = donorId;
    }

    public String getDonorName() {
        return donorName;
    }

    public void setDonorName(String donorName) {
        this.donorName = donorName;
    }

    public String getRequesterId() {
        return requesterId;
    }

    public void setRequesterId(String requesterId) {
        this.requesterId = requesterId;
    }

    public String getRequesterName() {
        return requesterName;
    }

    public void setRequesterName(String requesterName) {
        this.requesterName = requesterName;
    }

    public String getRequesterRole() {
        return requesterRole;
    }

    public void setRequesterRole(String requesterRole) {
        this.requesterRole = requesterRole;
    }

    public String getRequesterPhone() {
        return requesterPhone;
    }

    public void setRequesterPhone(String requesterPhone) {
        this.requesterPhone = requesterPhone;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }

    public void setRequestedQuantity(int requestedQuantity) {
        this.requestedQuantity = requestedQuantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPickupAddress() {
        return pickupAddress;
    }

    public void setPickupAddress(String pickupAddress) {
        this.pickupAddress = pickupAddress;
    }

    public Timestamp getPickupDateTime() {
        return pickupDateTime;
    }

    public void setPickupDateTime(Timestamp pickupDateTime) {
        this.pickupDateTime = pickupDateTime;
    }

    public String getPickupSlotText() {
        return pickupSlotText;
    }

    public void setPickupSlotText(String pickupSlotText) {
        this.pickupSlotText = pickupSlotText;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isDonorRated() {
        return donorRated;
    }

    public void setDonorRated(boolean donorRated) {
        this.donorRated = donorRated;
    }

    public boolean isRequesterRated() {
        return requesterRated;
    }

    public void setRequesterRated(boolean requesterRated) {
        this.requesterRated = requesterRated;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getDonorResponse() {
        return donorResponse;
    }

    public void setDonorResponse(String donorResponse) {
        this.donorResponse = donorResponse;
    }

    public Timestamp getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(Timestamp respondedAt) {
        this.respondedAt = respondedAt;
    }

    public Timestamp getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Timestamp completedAt) {
        this.completedAt = completedAt;
    }

    @PropertyName("isDemo")
    public boolean isDemo() {
        return demo;
    }

    @PropertyName("isDemo")
    public void setDemo(boolean demo) {
        this.demo = demo;
    }

    public String getDemoBatchId() {
        return demoBatchId;
    }

    public void setDemoBatchId(String demoBatchId) {
        this.demoBatchId = demoBatchId;
    }

    public String getDonorRole() {
        return donorRole;
    }

    public void setDonorRole(String donorRole) {
        this.donorRole = donorRole;
    }

    public String getAcceptedByUid() {
        return acceptedByUid;
    }

    public void setAcceptedByUid(String acceptedByUid) {
        this.acceptedByUid = acceptedByUid;
    }

    public String getAcceptedByRole() {
        return acceptedByRole;
    }

    public void setAcceptedByRole(String acceptedByRole) {
        this.acceptedByRole = acceptedByRole;
    }

    public String getAcceptedByName() {
        return acceptedByName;
    }

    public void setAcceptedByName(String acceptedByName) {
        this.acceptedByName = acceptedByName;
    }

    public Timestamp getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(Timestamp acceptedAt) {
        this.acceptedAt = acceptedAt;
    }

    public int getAcceptedQuantity() {
        return acceptedQuantity;
    }

    public void setAcceptedQuantity(int acceptedQuantity) {
        this.acceptedQuantity = acceptedQuantity;
    }

    public int getCompletedQuantity() {
        return completedQuantity;
    }

    public void setCompletedQuantity(int completedQuantity) {
        this.completedQuantity = completedQuantity;
    }

    public Timestamp getHandedOverAt() {
        return handedOverAt;
    }

    public void setHandedOverAt(Timestamp handedOverAt) {
        this.handedOverAt = handedOverAt;
    }

    public boolean isDonorHandedOver() {
        return donorHandedOver;
    }

    public void setDonorHandedOver(boolean donorHandedOver) {
        this.donorHandedOver = donorHandedOver;
    }

    public boolean isReceiverConfirmed() {
        return receiverConfirmed;
    }

    public void setReceiverConfirmed(boolean receiverConfirmed) {
        this.receiverConfirmed = receiverConfirmed;
    }

    @Exclude
    public int getEffectiveAcceptedQuantity() {
        if (acceptedQuantity > 0) {
            return acceptedQuantity;
        }
        if (Constants.REQ_STATUS_ACCEPTED.equals(status)
                || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(status)
                || Constants.REQ_STATUS_PICKED_UP.equals(status)
                || Constants.REQ_STATUS_HANDED_OVER.equals(status)
                || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(status)
                || Constants.REQ_STATUS_COMPLETED.equals(status)) {
            return Math.max(0, requestedQuantity);
        }
        return 0;
    }

    @Exclude
    public int getEffectiveCompletedQuantity() {
        if (completedQuantity > 0) {
            return completedQuantity;
        }
        if (Constants.REQ_STATUS_COMPLETED.equals(status)) {
            return getEffectiveAcceptedQuantity();
        }
        return 0;
    }

    @Exclude
    public String getFormattedRequesterRole() {
        return Constants.formatRoleDisplay(requesterRole, "");
    }

    @Exclude
    public String getEffectiveAcceptedByName() {
        if (acceptedByName != null && !acceptedByName.trim().isEmpty()) {
            return acceptedByName.trim();
        }
        return donorName != null && !donorName.trim().isEmpty() ? donorName.trim() : "Donor";
    }

    @Exclude
    public String getEffectiveAcceptedByRole() {
        // Guard against historical malformed records that stored requester role or "NGO" in acceptedByRole
        if (acceptedByRole != null && !acceptedByRole.trim().isEmpty()
                && !Constants.ROLE_NGO.equalsIgnoreCase(acceptedByRole)
                && !Constants.ROLE_RECEIVER.equalsIgnoreCase(acceptedByRole)) {
            return acceptedByRole;
        }
        return donorRole != null && !donorRole.trim().isEmpty()
                ? Constants.formatRoleDisplay(Constants.ROLE_DONOR, donorRole)
                : "Donor";
    }
}
