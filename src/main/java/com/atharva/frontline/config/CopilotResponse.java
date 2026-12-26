package com.atharva.frontline.config;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CopilotResponse {

    private String response;
    private String mode;

}
