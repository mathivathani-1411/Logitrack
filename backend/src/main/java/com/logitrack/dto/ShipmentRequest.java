package com.logitrack.dto;
import jakarta.validation.constraints.NotBlank;
public class ShipmentRequest {
    @NotBlank private String productName;
    @NotBlank private String senderName;
    private String senderPhone;
    @NotBlank private String receiverName;
    private String receiverPhone;
    @NotBlank private String originAddress;
    @NotBlank private String destinationAddress;
    private Long customerId;
    public String getProductName(){return productName;} public void setProductName(String v){productName=v;}
    public String getSenderName(){return senderName;} public void setSenderName(String v){senderName=v;}
    public String getSenderPhone(){return senderPhone;} public void setSenderPhone(String v){senderPhone=v;}
    public String getReceiverName(){return receiverName;} public void setReceiverName(String v){receiverName=v;}
    public String getReceiverPhone(){return receiverPhone;} public void setReceiverPhone(String v){receiverPhone=v;}
    public String getOriginAddress(){return originAddress;} public void setOriginAddress(String v){originAddress=v;}
    public String getDestinationAddress(){return destinationAddress;} public void setDestinationAddress(String v){destinationAddress=v;}
    public Long getCustomerId(){return customerId;} public void setCustomerId(Long v){customerId=v;}
}
