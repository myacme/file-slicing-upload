package com.chinapopin.fileslicing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DownloadResponse {
    
    private String fileId;
    
    private String fileName;
    
    private Long fileSize;
    
    private String md5;
    
    private Boolean supportRange;  // 是否支持范围下载
}
