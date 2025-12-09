package com.api.snapentry.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Getter
@Configuration
public class DocumentAIConfig {

    private final String projectId = "norse-retina-479511-n6" ;

    private final String location ="eu";

    private final String processorId = "f1303a08bec61749";

}