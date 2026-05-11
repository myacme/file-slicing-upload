# 项目结构

```
file-slicing-upload/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/chinapopin/fileslicing/
│   │   │       ├── FileSlicingApplication.java          # Spring Boot启动类
│   │   │       ├── config/
│   │   │       │   └── FileUploadConfig.java            # 文件上传配置类
│   │   │       ├── controller/
│   │   │       │   └── FileController.java              # REST API控制器
│   │   │       ├── service/
│   │   │       │   ├── FileSliceService.java            # 文件分片处理服务
│   │   │       │   └── Md5Service.java                  # MD5计算服务
│   │   │       └── dto/
│   │   │           ├── ApiResponse.java                 # 统一响应格式
│   │   │           ├── ChunkUploadRequest.java          # 分片上传请求DTO
│   │   │           ├── DownloadResponse.java            # 下载响应DTO
│   │   │           └── FileMergeRequest.java            # 文件合并请求DTO
│   │   └── resources/
│   │       ├── application.yml                          # 应用配置文件
│   │       └── static/
│   │           └── index.html                           # 前端测试页面
│   └── test/
│       └── java/
├── pom.xml                                              # Maven配置文件
└── README.md                                            # 项目说明文档
```

## 核心文件说明

### 1. FileSlicingApplication.java
Spring Boot应用启动类，包含main方法。

### 2. FileUploadConfig.java
文件上传配置类，从application.yml读取配置并初始化上传目录。
- chunkPath: 分片文件存储路径
- mergedPath: 合并后文件存储路径
- chunkSize: 分片大小（默认5MB）

### 3. FileController.java
REST API控制器，提供以下接口：
- POST /api/file/init - 初始化上传任务
- POST /api/file/upload/chunk - 上传文件分片
- GET /api/file/chunks/{fileId} - 查询已上传的分片
- POST /api/file/merge - 合并文件分片
- GET /api/file/download/{fileId}/{fileName} - 下载文件（支持断点续传）
- GET /api/file/info/{fileId}/{fileName} - 获取文件信息

### 4. FileSliceService.java
文件分片服务，核心业务逻辑：
- uploadChunk(): 上传单个分片并校验MD5
- mergeChunks(): 合并所有分片成完整文件
- getUploadedChunks(): 查询已上传的分片列表（用于断点续传）
- getMergedFile(): 获取合并后的文件

### 5. Md5Service.java
MD5计算服务：
- calculateFileMd5(): 计算文件的MD5值
- calculateMd5(): 计算字节数组或输入流的MD5值
- verifyFileMd5(): 验证文件MD5值

### 6. DTO类
- ApiResponse: 统一的API响应格式
- ChunkUploadRequest: 分片上传请求参数
- FileMergeRequest: 文件合并请求参数
- DownloadResponse: 文件下载响应信息

### 7. application.yml
应用配置文件，包含：
- 服务器端口
- 文件上传大小限制
- 文件存储路径配置

### 8. index.html
前端测试页面，提供：
- 文件选择和上传功能
- 实时进度显示
- 断点续传支持
- 文件下载功能
- 日志输出
