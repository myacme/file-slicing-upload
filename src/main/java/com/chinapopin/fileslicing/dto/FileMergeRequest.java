package com.chinapopin.fileslicing.dto;

import lombok.Data;

@Data
public class FileMergeRequest {
    
    private String fileId;        // 文件唯一标识
    
    private String fileName;      // 文件名
    
    private Integer totalChunks;  // 总分片数
    
    private String fileMd5;       // 整个文件的MD5值
}
