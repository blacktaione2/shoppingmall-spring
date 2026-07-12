package com.example.shoppingmall.member.entity;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Data;

@Entity
@Data
@Table(name = "EMAIL_VERIFY")
public class EmailVerify {

    @Id
    @Column(name = "EMAIL")
    private String email;

    @Column(name = "AUTHCODE")
    private String authcode;

    @Column(name = "LOGTIME")
    @Temporal(TemporalType.TIMESTAMP)
    private Date logtime;
}