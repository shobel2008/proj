//package com.cognicx.ivx.asterisk.customEvent;
//
//import jakarta.persistence.*;
//import lombok.Getter;
//import lombok.RequiredArgsConstructor;
//import lombok.Setter;
//import lombok.ToString;
//
//
//@Getter
//@Setter
//@ToString
////@RequiredArgsConstructor
//@Entity
//public class ContactDet {
//
////    @GeneratedValue(strategy = GenerationType.IDENTITY)
////    private Long id;
//
//    @Id
//    @GeneratedValue(strategy = GenerationType.SEQUENCE)
//    @Column(name = "id", nullable = false)
//    private Long id;
//
//    @Column(name = "campaign_id", nullable = false)
//    private String campaignId;
//
//    @Column(name = "phone_number",nullable = false)
//    private String phoneNumber;
//
//    @Column(name = "call_status")
//    private String callStatus;
//
//    public ContactDet(String campaignId, String phoneNumber, String callStatus) {
//        this.campaignId=campaignId;
//        this.id=getId();
//        this.phoneNumber=phoneNumber;
//        this.callStatus=callStatus;
//    }
//}