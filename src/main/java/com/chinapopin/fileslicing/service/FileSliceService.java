package com.chinapopin.fileslicing.service;

import com.chinapopin.fileslicing.config.FileUploadConfig;
import com.chinapopin.fileslicing.dto.FileMergeRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文件分片服务类
 * 负责处理大文件的分片上传、合并、查询等功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileSliceService {
    
    /** 文件上传配置，包含存储路径等信息 */
    private final FileUploadConfig fileUploadConfig;
    
    /** MD5计算服务，用于文件完整性校验 */
    private final Md5Service md5Service;
    
    /**
     * 上传单个文件分片
     * 接收前端上传的分片数据，保存到服务器并进行MD5校验
     *
     * @param chunk      分片文件数据
     * @param fileId     文件唯一标识，用于区分不同文件的分片
     * @param fileName   原始文件名
     * @param chunkIndex 当前分片的索引（从0开始）
     * @param totalChunks 总分片数量
     * @param chunkMd5   前端计算的分片MD5值，用于校验
     * @throws IOException 文件写入或MD5校验失败时抛出
     */
    public void uploadChunk(MultipartFile chunk, String fileId, String fileName, 
                           Integer chunkIndex, Integer totalChunks, String chunkMd5) throws IOException {
        
        // 步骤1：构建分片存储目录的绝对路径
        // 格式：{chunkPath}/{fileId}，例如：/project/file/chunks/file_123456
        File baseDir = new File(fileUploadConfig.getChunkPath()).getAbsoluteFile();
        String chunkDir = baseDir.getAbsolutePath() + File.separator + fileId;
        File dir = new File(chunkDir);
        
        // 步骤2：如果目录不存在，则创建目录（包括父目录）
        if (!dir.exists()) {
            dir.mkdirs();
            log.info("创建分片目录: {}", dir.getAbsolutePath());
        }
        
        // 步骤3：生成分片文件名，格式为 chunk_0, chunk_1, chunk_2 ...
        String chunkFileName = "chunk_" + chunkIndex;
        File chunkFile = new File(dir, chunkFileName);
        
        // 步骤4：将分片数据写入文件
        // 使用InputStream方式而非transferTo()，避免Tomcat临时目录问题
        try (java.io.InputStream inputStream = chunk.getInputStream();
             java.io.FileOutputStream outputStream = new java.io.FileOutputStream(chunkFile)) {
            // 使用8KB缓冲区，逐块读取写入，减少内存占用
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            // 确保数据完全写入磁盘
            outputStream.flush();
        }
        
        // 步骤5：计算已保存文件的MD5值，并与前端传来的MD5进行比对
        // 确保分片在传输过程中没有损坏或篡改
        String actualMd5 = md5Service.calculateFileMd5(chunkFile);
        if (!actualMd5.equalsIgnoreCase(chunkMd5)) {
            // MD5不匹配，删除错误的分片文件
            chunkFile.delete();
            throw new IOException("分片MD5校验失败，期望: " + chunkMd5 + ", 实际: " + actualMd5);
        }
        
        // 步骤6：记录成功日志，包含文件大小信息
        log.info("分片上传成功: fileId={}, fileName={}, chunkIndex={}/{}, 文件大小={}", 
                fileId, fileName, chunkIndex, totalChunks, chunkFile.length());
    }
    
    /**
     * 合并文件分片
     */
    public String mergeChunks(FileMergeRequest request) throws IOException {
        String fileId = request.getFileId();
        String fileName = request.getFileName();
        Integer totalChunks = request.getTotalChunks();
        String fileMd5 = request.getFileMd5();
        
        // 获取分片目录（使用绝对路径）
        File baseChunkDir = new File(fileUploadConfig.getChunkPath()).getAbsoluteFile();
        String chunkDir = baseChunkDir.getAbsolutePath() + File.separator + fileId;
        File dir = new File(chunkDir);
        
        if (!dir.exists()) {
            throw new IOException("分片目录不存在: " + chunkDir);
        }
        
        // 获取所有分片文件并排序
        File[] chunkFiles = dir.listFiles((d, name) -> name.startsWith("chunk_"));
        if (chunkFiles == null || chunkFiles.length != totalChunks) {
            throw new IOException("分片文件数量不匹配，期望: " + totalChunks + 
                    ", 实际: " + (chunkFiles == null ? 0 : chunkFiles.length));
        }
        
        // 按分片索引排序
        List<File> sortedChunks = new ArrayList<>();
        for (int i = 0; i < totalChunks; i++) {
            File chunkFile = new File(dir, "chunk_" + i);
            if (!chunkFile.exists()) {
                throw new IOException("分片文件缺失: chunk_" + i);
            }
            sortedChunks.add(chunkFile);
        }
        
        // 创建合并后的文件（使用绝对路径）
        File baseMergedDir = new File(fileUploadConfig.getMergedPath()).getAbsoluteFile();
        if (!baseMergedDir.exists()) {
            baseMergedDir.mkdirs();
            log.info("创建合并文件目录: {}", baseMergedDir.getAbsolutePath());
        }
        String mergedFilePath = baseMergedDir.getAbsolutePath() + File.separator + fileId + "_" + fileName;
        File mergedFile = new File(mergedFilePath);
        
        // 使用RandomAccessFile合并文件
        try (RandomAccessFile raf = new RandomAccessFile(mergedFile, "rw")) {
            for (File chunkFile : sortedChunks) {
                byte[] chunkData = Files.readAllBytes(chunkFile.toPath());
                raf.write(chunkData);
            }
        }
        
        // 验证合并后文件的MD5
        if (fileMd5 != null && !fileMd5.isEmpty()) {
            String actualMd5 = md5Service.calculateFileMd5(mergedFile);
            if (!actualMd5.equalsIgnoreCase(fileMd5)) {
                mergedFile.delete();
                throw new IOException("文件MD5校验失败，期望: " + fileMd5 + ", 实际: " + actualMd5);
            }
            log.info("文件MD5校验成功: {}", fileMd5);
        }
        
        // 清理分片文件
//        deleteDirectory(dir);
        
        log.info("文件合并成功: fileId={}, fileName={}, size={}", 
                fileId, fileName, mergedFile.length());
        
        return mergedFilePath;
    }
    
    /**
     * 检查分片上传状态
     */
    public List<Integer> getUploadedChunks(String fileId) {
        File baseChunkDir = new File(fileUploadConfig.getChunkPath()).getAbsoluteFile();
        String chunkDir = baseChunkDir.getAbsolutePath() + File.separator + fileId;
        File dir = new File(chunkDir);
        
        List<Integer> uploadedChunks = new ArrayList<>();
        
        if (!dir.exists()) {
            return uploadedChunks;
        }
        
        File[] chunkFiles = dir.listFiles((d, name) -> name.startsWith("chunk_"));
        if (chunkFiles != null) {
            Pattern pattern = Pattern.compile("chunk_(\\d+)");
            for (File chunkFile : chunkFiles) {
                Matcher matcher = pattern.matcher(chunkFile.getName());
                if (matcher.matches()) {
                    uploadedChunks.add(Integer.parseInt(matcher.group(1)));
                }
            }
        }
        
        uploadedChunks.sort(Comparator.naturalOrder());
        return uploadedChunks;
    }
    
    /**
     * 获取文件信息用于下载
     */
    public File getMergedFile(String fileId, String fileName) {
        File baseMergedDir = new File(fileUploadConfig.getMergedPath()).getAbsoluteFile();
        String mergedFilePath = baseMergedDir.getAbsolutePath() + File.separator + fileId + "_" + fileName;
        File file = new File(mergedFilePath);
        
        if (!file.exists()) {
            return null;
        }
        
        return file;
    }
    
    /**
     * 删除目录及其内容
     */
    private void deleteDirectory(File directory) {
        if (directory.exists()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        deleteDirectory(file);
                    } else {
                        file.delete();
                    }
                }
            }
            directory.delete();
        }
    }
    
    /**
     * 初始化上传任务
     */
    public void initUpload(String fileId) {
        File baseChunkDir = new File(fileUploadConfig.getChunkPath()).getAbsoluteFile();
        String chunkDir = baseChunkDir.getAbsolutePath() + File.separator + fileId;
        File dir = new File(chunkDir);
        if (!dir.exists()) {
            dir.mkdirs();
            log.info("初始化上传目录: {}", dir.getAbsolutePath());
        }
    }
}
