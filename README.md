# 大文件切片上传下载系统

## 项目简介

这是一个基于 Spring Boot 的大文件切片上传下载系统，支持以下核心功能：

- ✅ **分片上传** - 将大文件切分成小块（默认5MB）上传
- ✅ **MD5校验** - 每个分片和完整文件都进行MD5值计算和校验
- ✅ **断点续传** - 支持上传中断后继续上传，已上传的分片不会重复上传
- ✅ **分片合并** - 后端接收所有分片后自动合并成完整文件
- ✅ **断点续传下载** - 支持HTTP Range协议的断点续传下载
- ✅ **进度显示** - 前端实时显示上传进度

## 技术栈

- Java 21
- Spring Boot 3.2.0
- Lombok
- Commons Codec (MD5计算)
- 原生JavaScript (前端测试页面)

## 项目结构

```
src/main/java/com/chinapopin/fileslicing/
├── FileSlicingApplication.java          # 启动类
├── config/
│   └── FileUploadConfig.java            # 文件上传配置
├── controller/
│   └── FileController.java              # 文件上传下载接口
├── service/
│   ├── FileSliceService.java            # 文件分片服务
│   └── Md5Service.java                  # MD5计算服务
└── dto/
    ├── ChunkUploadRequest.java          # 分片上传请求
    ├── FileMergeRequest.java            # 文件合并请求
    ├── DownloadResponse.java            # 下载响应
    └── ApiResponse.java                 # 统一响应格式

src/main/resources/
├── application.yml                      # 应用配置
└── static/
    └── index.html                       # 前端测试页面
```

## 快速开始

### 1. 编译项目

```bash
mvn clean package
```

### 2. 运行应用

```bash
mvn spring-boot:run
```

或者直接运行jar包：

```bash
java -jar target/file-slicing-upload-1.0-SNAPSHOT.jar
```

### 3. 访问测试页面

打开浏览器访问：http://localhost:8080

## API接口说明

### 1. 初始化上传任务

**接口**: `POST /api/file/init`

**请求体**:
```json
{
  "fileId": "file_1234567890_abc"
}
```

**响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "fileId": "file_1234567890_abc",
    "chunkSize": 5242880
  }
}
```

### 2. 上传文件分片

**接口**: `POST /api/file/upload/chunk`

**请求参数** (multipart/form-data):
- `file`: 分片文件
- `fileId`: 文件唯一标识
- `fileName`: 文件名
- `chunkIndex`: 当前分片索引（从0开始）
- `totalChunks`: 总分片数
- `chunkMd5`: 分片MD5值
- `fileMd5`: 整个文件的MD5值（可选）

**响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": null
}
```

### 3. 查询已上传的分片

**接口**: `GET /api/file/chunks/{fileId}`

**响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": [0, 1, 2, 3, 4]
}
```

### 4. 合并文件分片

**接口**: `POST /api/file/merge`

**请求体**:
```json
{
  "fileId": "file_1234567890_abc",
  "fileName": "test.zip",
  "totalChunks": 10,
  "fileMd5": "d41d8cd98f00b204e9800998ecf8427e"
}
```

**响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "fileId": "file_1234567890_abc",
    "fileName": "test.zip",
    "fileSize": 52428800,
    "md5": "d41d8cd98f00b204e9800998ecf8427e"
  }
}
```

### 5. 下载文件

**接口**: `GET /api/file/download/{fileId}/{fileName}`

**支持断点续传**: 可以在请求头中添加 `Range: bytes=0-1023` 来下载指定范围

**响应**: 
- 完整下载: HTTP 200
- 部分下载: HTTP 206 (Content-Range: bytes 0-1023/52428800)

### 6. 获取文件信息

**接口**: `GET /api/file/info/{fileId}/{fileName}`

**响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "fileId": "file_1234567890_abc",
    "fileName": "test.zip",
    "fileSize": 52428800,
    "md5": "d41d8cd98f00b204e9800998ecf8427e",
    "supportRange": true
  }
}
```

## 配置说明

在 `application.yml` 中可以配置以下参数：

```yaml
server:
  port: 8080

spring:
  servlet:
    multipart:
      max-file-size: 100MB      # 单个文件最大大小
      max-request-size: 100MB   # 请求最大大小

file:
  upload:
    path: ./uploads             # 上传根目录
    chunk-path: ./uploads/chunks    # 分片存储目录
    merged-path: ./uploads/merged   # 合并文件存储目录
    chunk-size: 5242880         # 分片大小（字节），默认5MB
```

## 使用示例

### 前端JavaScript示例

```javascript
const CHUNK_SIZE = 5 * 1024 * 1024; // 5MB
const file = document.getElementById('fileInput').files[0];
const fileId = 'file_' + Date.now();
const totalChunks = Math.ceil(file.size / CHUNK_SIZE);

// 1. 初始化上传
await fetch('/api/file/init', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fileId: fileId })
});

// 2. 上传分片
for (let i = 0; i < totalChunks; i++) {
    const start = i * CHUNK_SIZE;
    const end = Math.min(start + CHUNK_SIZE, file.size);
    const chunk = file.slice(start, end);
    
    // 计算分片MD5
    const chunkMd5 = await calculateMd5(chunk);
    
    const formData = new FormData();
    formData.append('file', chunk);
    formData.append('fileId', fileId);
    formData.append('fileName', file.name);
    formData.append('chunkIndex', i);
    formData.append('totalChunks', totalChunks);
    formData.append('chunkMd5', chunkMd5);
    
    await fetch('/api/file/upload/chunk', {
        method: 'POST',
        body: formData
    });
}

// 3. 合并文件
await fetch('/api/file/merge', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
        fileId: fileId,
        fileName: file.name,
        totalChunks: totalChunks
    })
});

// 4. 下载文件
window.location.href = `/api/file/download/${fileId}/${file.name}`;
```

## 核心特性说明

### MD5校验机制

1. **分片MD5校验**: 前端计算每个分片的MD5值，上传到后端后，后端重新计算并校验，确保分片传输完整
2. **文件MD5校验**: 所有分片合并后，计算完整文件的MD5值，可以与前端提供的MD5值比对，确保文件完整性

### 断点续传机制

1. **上传断点续传**: 
   - 前端先调用 `/api/file/chunks/{fileId}` 查询已上传的分片
   - 跳过已上传的分片，只上传未完成的分片
   
2. **下载断点续传**: 
   - 支持HTTP Range协议
   - 前端可以在请求头中指定 `Range: bytes=start-end`
   - 后端返回HTTP 206状态码和部分文件内容

### 文件存储

- 分片文件存储在: `./uploads/chunks/{fileId}/chunk_0, chunk_1, ...`
- 合并后的文件存储在: `./uploads/merged/{fileId}_{fileName}`
- 合并完成后自动删除分片文件

## 注意事项

1. **文件大小限制**: 默认最大100MB，可在 `application.yml` 中调整
2. **分片大小**: 默认5MB，可根据网络状况调整，建议1-10MB
3. **存储空间**: 确保服务器有足够的存储空间存放分片和合并后的文件
4. **并发控制**: 当前实现是单线程合并，大文件可能需要较长时间
5. **安全性**: 生产环境需要添加用户认证、文件类型校验、病毒扫描等功能

## 性能优化建议

1. **异步合并**: 对于超大文件，可以使用异步方式合并，避免阻塞请求
2. **并发上传**: 前端可以并发上传多个分片（注意浏览器并发限制）
3. **CDN加速**: 下载时可以结合CDN提升速度
4. **云存储**: 可以将文件存储到OSS、S3等云存储服务
5. **数据库记录**: 添加数据库记录文件元信息，方便管理和查询

## 常见问题

**Q: 上传失败后如何继续？**  
A: 刷新页面后重新选择同一个文件，系统会自动查询已上传的分片并跳过。

**Q: 如何修改分片大小？**  
A: 修改 `application.yml` 中的 `file.upload.chunk-size` 配置，同时前端也要同步修改。

**Q: 支持多大的文件？**  
A: 理论上没有上限，但受限于服务器存储空间和 `max-file-size` 配置。

**Q: 如何清理过期文件？**  
A: 可以编写定时任务定期清理 `uploads` 目录下的文件。

## 许可证

MIT License
