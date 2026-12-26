package com.skillconnect.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI skillConnectOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("Skill Connect Web Services API")
                .version("1.0.0")
                .description("RESTful and SOAP Web Service platform connecting customers with verified local skilled professionals. "
                    + "WSDL specification is available at /ws/skillconnect.wsdl.")
                .contact(new Contact().name("Skill Connect Engineering Team")))
            .components(new Components()
                .addSecuritySchemes("bearerAuth", new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("64-char hex session token")));
    }
}
