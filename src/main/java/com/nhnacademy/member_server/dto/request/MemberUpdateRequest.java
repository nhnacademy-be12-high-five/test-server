package com.nhnacademy.member_server.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.nhnacademy.member_server.dto.response.MemberResponse;
import com.nhnacademy.member_server.entity.Gender;
import com.nhnacademy.member_server.entity.Member;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Builder
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class MemberUpdateRequest {
    @Email
    private String email;

    @Pattern(regexp = "^\\d{3}-\\d{3,4}-\\d{4}$")
    private String phone;

    private Gender gender;

}
