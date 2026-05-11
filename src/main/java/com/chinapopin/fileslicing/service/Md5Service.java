package com.chinapopin.fileslicing.service;

import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * MD5计算服务类
 * 提供文件和数据MD5值计算功能，用于数据完整性校验
 */
@Service
public class Md5Service {
    
    /**
     * 计算文件的MD5值
     * 使用Apache Commons Codec库进行MD5计算
     *
     * @param file 要计算MD5的文件
     * @return 32位小写十六进制MD5字符串
     * @throws IOException 文件读取失败时抛出
     */
    public String calculateFileMd5(File file) throws IOException {
        // 使用try-with-resources自动关闭文件流
        try (FileInputStream fis = new FileInputStream(file)) {
            return DigestUtils.md5Hex(fis);
        }
    }
    
    /**
     * 计算字节数组的MD5值
     * 适用于内存中数据的MD5计算
     *
     * @param data 要计算MD5的字节数组
     * @return 32位小写十六进制MD5字符串
     */
    public String calculateMd5(byte[] data) {
        return DigestUtils.md5Hex(data);
    }
    
    /**
     * 计算输入流的MD5值
     * 适用于从网络或其他来源获取的数据流
     *
     * @param inputStream 要计算MD5的输入流
     * @return 32位小写十六进制MD5字符串
     * @throws IOException 流读取失败时抛出
     */
    public String calculateMd5(InputStream inputStream) throws IOException {
        return DigestUtils.md5Hex(inputStream);
    }
    
    /**
     * 验证文件MD5值是否与期望值匹配
     * 用于文件完整性校验，确保文件未被篡改或损坏
     *
     * @param file       要验证的文件
     * @param expectedMd5 期望的MD5值
     * @return true-匹配，false-不匹配
     * @throws IOException 文件读取失败时抛出
     */
    public boolean verifyFileMd5(File file, String expectedMd5) throws IOException {
        // 计算实际MD5值
        String actualMd5 = calculateFileMd5(file);
        // 忽略大小写进行比较
        return actualMd5.equalsIgnoreCase(expectedMd5);
    }
}
