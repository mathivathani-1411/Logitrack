package com.logitrack.dto;
import com.logitrack.model.ShipmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
public class StatusRequest {
    @NotNull
    private ShipmentStatus status;
    @Size(max = 255)
    private String location;
    @Size(max = 500)
    private String failureReason;
    private String note;
    public ShipmentStatus getStatus(){return status;} public void setStatus(ShipmentStatus v){status=v;}
    public String getLocation(){return location;} public void setLocation(String v){location=v;}
    public String getFailureReason(){return failureReason;} public void setFailureReason(String v){failureReason=v;}
    public String getNote(){return note;} public void setNote(String v){note=v;}
}
