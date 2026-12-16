package com.trackit.investmentservice.config;

import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Map;

@Configuration
public class OpenApiConfig {

    //Responses always contain every field, and @Nullable marks the ones that can be null.
    //Without this the web app's generated types would treat every field as possibly missing.
    @Bean
    public OpenApiCustomizer requiredResponseFields() {
        return openApi -> openApi.getComponents().getSchemas().forEach((name, schema) -> {
            if (name.endsWith("ResponseDTO") || name.equals("RelatedDTO")) {
                requireAllFields(schema);
            }
        });
    }

    //The web app never sends it. It's added on the way: by the dev server for now, by the gateway later.
    @Bean
    public OperationCustomizer optionalUserHeader() {
        return (operation, method) -> {
            if (operation.getParameters() != null) {
                operation.getParameters().stream()
                        .filter(parameter -> "X-User-Id".equals(parameter.getName()))
                        .forEach(parameter -> parameter.setRequired(false));
            }
            return operation;
        };
    }

    private void requireAllFields(Schema<?> schema) {
        Map<String, ?> fields = schema.getProperties();
        schema.setRequired(new ArrayList<>(fields.keySet()));
    }
}
