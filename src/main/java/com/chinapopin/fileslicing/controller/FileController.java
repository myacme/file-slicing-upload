package com.chinapopin.fileslicing.controller;

import com.chinapopin.fileslicing.config.FileUploadConfig;
import com.chinapopin.fileslicing.dto.ApiResponse;
import com.chinapopin.fileslicing.dto.DownloadResponse;
import com.chinapopin.fileslicing.dto.FileMergeRequest;
import com.chinapopin.fileslicing.service.FileSliceService;
import com.chinapopin.fileslicing.service.Md5Service;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 文件上传下载控制器
 * 提供分片上传、合并、下载等REST API接口
 */
@Slf4j
@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {
    
    /** 文件分片服务，处理分片上传和合并逻辑 */
    private final FileSliceService fileSliceService;
    
    /** MD5计算服务，用于文件校验 */
    private final Md5Service md5Service;
    
    /** 文件上传配置，包含存储路径、分片大小等 */
    private final FileUploadConfig fileUploadConfig;
    
    /**
     * 初始化上传任务
     * 创建分片存储目录，返回建议的分片大小
     *
     * @param request 请求体，包含fileId参数
     * @return 包含fileId和建议分片大小的响应
     */
    @PostMapping("/init")
    public ApiResponse<Map<String, Object>> initUpload(@RequestBody Map<String, String> request) {
        // 从请求中获取文件唯一标识
        String fileId = request.get("fileId");
        
        // 调用服务层初始化上传目录
        fileSliceService.initUpload(fileId);
        
        // 构建响应数据
        Map<String, Object> data = new HashMap<>();
        data.put("fileId", fileId);
        data.put("chunkSize", fileUploadConfig.getChunkSize());
        
        return ApiResponse.success(data);
    }
    
    /**
     * 上传文件分片
     * 接收前端上传的单个分片，保存并进行MD5校验
     *
     * @param chunk      分片文件数据
     * @param fileId     文件唯一标识
     * @param fileName   原始文件名
     * @param chunkIndex 当前分片索引（从0开始）
     * @param totalChunks 总分片数量
     * @param chunkMd5   分片的MD5值
     * @param fileMd5    整个文件的MD5值（可选）
     * @return 成功或失败的响应
     */
    @PostMapping("/upload/chunk")
    public ApiResponse<Void> uploadChunk(
            @RequestParam("file") MultipartFile chunk,
            @RequestParam("fileId") String fileId,
            @RequestParam("fileName") String fileName,
            @RequestParam("chunkIndex") Integer chunkIndex,
            @RequestParam("totalChunks") Integer totalChunks,
            @RequestParam("chunkMd5") String chunkMd5,
            @RequestParam(value = "fileMd5", required = false) String fileMd5) {
        
        try {
            // 调用服务层处理分片上传和MD5校验
            fileSliceService.uploadChunk(chunk, fileId, fileName, chunkIndex, totalChunks, chunkMd5);
            return ApiResponse.success();
        } catch (IOException e) {
            // 记录错误日志并返回失败响应
            log.error("分片上传失败", e);
            return ApiResponse.error("分片上传失败: " + e.getMessage());
        }
    }
    
    /**
     * 查询已上传的分片
     * 用于断点续传，返回已成功上传的分片索引列表
     *
     * @param fileId 文件唯一标识
     * @return 已上传的分片索引列表，如 [0, 1, 3, 5]
     */
    @GetMapping("/chunks/{fileId}")
    public ApiResponse<List<Integer>> getUploadedChunks(@PathVariable String fileId) {
        List<Integer> uploadedChunks = fileSliceService.getUploadedChunks(fileId);
        return ApiResponse.success(uploadedChunks);
    }
    
    /**
     * 合并文件分片
     * 将所有上传成功的分片按顺序合并成完整文件，并进行MD5校验
     *
     * @param request 合并请求，包含fileId、fileName、totalChunks、fileMd5
     * @return 合并后的文件信息，包括文件大小和MD5
     */
    @PostMapping("/merge")
    public ApiResponse<Map<String, Object>> mergeChunks(@RequestBody FileMergeRequest request) {
        try {
            // 调用服务层合并分片
            String mergedFilePath = fileSliceService.mergeChunks(request);
            
            // 计算合并后文件的MD5值
            File mergedFile = new File(mergedFilePath);
            String md5 = md5Service.calculateFileMd5(mergedFile);
            
            // 构建响应数据
            Map<String, Object> data = new HashMap<>();
            data.put("fileId", request.getFileId());
            data.put("fileName", request.getFileName());
            data.put("fileSize", mergedFile.length());
            data.put("md5", md5);
            
            return ApiResponse.success(data);
        } catch (IOException e) {
            // 记录错误日志并返回失败响应
            log.error("文件合并失败", e);
            return ApiResponse.error("文件合并失败: " + e.getMessage());
        }
    }
    
    /**
     * 下载文件（支持断点续传）
     * 支持HTTP Range协议，可以实现断点续传和多线程下载
     *
     * @param fileId   文件唯一标识
     * @param fileName 文件名
     * @param range    HTTP Range请求头，格式：bytes=start-end（可选）
     * @return 文件内容或部分内容
     */
    @GetMapping("/download/{fileId}/{fileName}")
    public ResponseEntity<Resource> downloadFile(
            @PathVariable String fileId,
            @PathVariable String fileName,
            @RequestHeader(value = "Range", required = false) String range) {
        
        // 步骤1：获取合并后的文件对象
        File file = fileSliceService.getMergedFile(fileId, fileName);
        if (file == null || !file.exists()) {
            // 文件不存在，返回404
            return ResponseEntity.notFound().build();
        }
        
        // 将File包装为Resource对象
        Resource resource = new FileSystemResource(file);
        
        try {
            // 步骤2：对文件名进行URL编码，处理中文和特殊字符
            String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
                    .replaceAll("\\+", "%20");
            
            // 步骤3：设置响应头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM); // 二进制流类型
            headers.setContentDispositionFormData("attachment", encodedFileName); // 附件下载
            
            long fileSize = file.length();
            
            // 步骤4：判断是否为断点续传请求（检查Range请求头）
            if (range != null && range.startsWith("bytes=")) {
                // 解析Range头，提取起始和结束位置
                // 例如：bytes=0-1023 表示下载前1024字节
                String[] ranges = range.substring(6).split("-");
                long start = Long.parseLong(ranges[0]);
                long end = ranges.length > 1 ? Long.parseLong(ranges[1]) : fileSize - 1;
                
                // 验证范围是否有效
                if (start >= fileSize || end >= fileSize || start > end) {
                    // 范围无效，返回416状态码
                    return ResponseEntity.status(416).header("Content-Range", 
                            "bytes */" + fileSize).build();
                }
                
                // 步骤5：读取指定范围的文件内容
                long contentLength = end - start + 1;
                byte[] content = new byte[(int) contentLength];
                
                try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "r")) {
                    raf.seek(start); // 定位到起始位置
                    raf.readFully(content); // 读取指定长度的数据
                }
                
                // 步骤6：设置部分内容的响应头
                headers.setContentLength(contentLength);
                headers.set("Content-Range", "bytes " + start + "-" + end + "/" + fileSize);
                headers.set("Accept-Ranges", "bytes"); // 表明支持范围请求
                
                // 返回206状态码（部分内容）
                return ResponseEntity.status(206)
                        .headers(headers)
                        .body(new ByteArrayResource(content));
            } else {
                // 步骤7：完整文件下载
                headers.setContentLength(fileSize);
                headers.set("Accept-Ranges", "bytes"); // 表明支持范围请求
                
                // 返回200状态码（成功）
                return ResponseEntity.ok()
                        .headers(headers)
                        .body(resource);
            }
            
        } catch (IOException e) {
            // 记录IO异常日志
            log.error("文件下载失败", e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    /**
     * 获取文件信息
     * 返回文件的元数据，包括大小、MD5等，用于下载前验证
     *
     * @param fileId   文件唯一标识
     * @param fileName 文件名
     * @return 文件信息，包括fileId、fileName、fileSize、md5、supportRange
     */
    @GetMapping("/info/{fileId}/{fileName}")
    public ApiResponse<DownloadResponse> getFileInfo(
            @PathVariable String fileId,
            @PathVariable String fileName) {
        
        // 步骤1：获取文件对象
        File file = fileSliceService.getMergedFile(fileId, fileName);
        if (file == null || !file.exists()) {
            return ApiResponse.error("文件不存在");
        }
        
        try {
            // 步骤2：计算文件的MD5值
            String md5 = md5Service.calculateFileMd5(file);
            
            // 步骤3：构建响应对象
            DownloadResponse response = DownloadResponse.builder()
                    .fileId(fileId)
                    .fileName(fileName)
                    .fileSize(file.length())
                    .md5(md5)
                    .supportRange(true) // 标记支持断点续传
                    .build();
            
            return ApiResponse.success(response);
        } catch (IOException e) {
            // 记录错误日志
            log.error("获取文件信息失败", e);
            return ApiResponse.error("获取文件信息失败: " + e.getMessage());
        }
    }
}
