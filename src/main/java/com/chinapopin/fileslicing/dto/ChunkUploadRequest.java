package com.chinapopin.fileslicing.dto;

import lombok.Data;

@Data
public class ChunkUploadRequest {
    
    private String fileId;        // 文件唯一标识
    
    private String fileName;      // 文件名
    
    private Long totalSize;       // 文件总大小
    
    private Integer chunkIndex;   // 当前分片索引（从0开始）
    
    private Integer totalChunks;  // 总分片数
    
    private String chunkMd5;      // 分片MD5值
    
    private String fileMd5;       // 整个文件的MD5值（可选，最后一个分片上传时提供）
}
