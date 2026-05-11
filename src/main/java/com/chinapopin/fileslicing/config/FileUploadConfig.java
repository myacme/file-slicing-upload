package com.chinapopin.fileslicing.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.File;

@Data
@Component
@ConfigurationProperties(prefix = "file.upload")
public class FileUploadConfig {
    
    private String path = "./uploads";
    
    private String chunkPath = "./uploads/chunks";
    
    private String mergedPath = "./uploads/merged";
    
    private long chunkSize = 5242880; // 默认5MB
    
    @PostConstruct
    public void init() {
        File chunkDir = new File(chunkPath);
        if (!chunkDir.exists()) {
            chunkDir.mkdirs();
        }
        
        File mergedDir = new File(mergedPath);
        if (!mergedDir.exists()) {
            mergedDir.mkdirs();
        }
    }
}
