# 快速启动指南

## 环境要求

- JDK 21 或更高版本
- Maven 3.6+
- 现代浏览器（Chrome、Firefox、Edge等）

## 步骤1：克隆项目

```bash
cd E:\project\Java\aa-myproject\file-slicing-upload
```

## 步骤2：编译项目

```bash
mvn clean package
```

如果是首次运行，Maven会自动下载所有依赖。

## 步骤3：运行应用

### 方式一：使用Maven运行

```bash
mvn spring-boot:run
```

### 方式二：使用JAR包运行

```bash
java -jar target/file-slicing-upload-1.0-SNAPSHOT.jar
```

## 步骤4：访问测试页面

打开浏览器访问：http://localhost:8080

你会看到一个简洁的测试页面，包含：
- 文件上传区域
- 文件下载区域
- 日志输出区域

## 测试上传功能

1. **选择文件**：点击"选择文件"按钮，选择一个文件（建议先测试小文件）

2. **开始上传**：点击"开始上传"按钮

3. **观察进度**：
   - 进度条会实时显示上传进度
   - 日志区域会显示每个分片的上传状态
   - 可以看到MD5计算和校验的过程

4. **测试断点续传**：
   - 上传过程中点击"暂停"按钮
   - 等待几秒后再次点击"开始上传"
   - 系统会跳过已上传的分片，继续上传剩余分片

5. **查看结果**：
   - 上传完成后，日志会显示文件的MD5值
   - 在 `uploads/merged` 目录下可以找到合并后的文件

## 测试下载功能

1. **获取文件信息**：
   - 从上传成功的日志中记录 `fileId` 和 `fileName`
   - 或者查看 `uploads/merged` 目录下的文件名

2. **输入文件信息**：
   - 在"文件下载"区域输入 fileId 和 fileName

3. **点击下载**：点击"下载文件"按钮

4. **验证文件**：下载完成后，对比原文件和下载文件的MD5值

## API测试示例

### 使用curl测试

#### 1. 初始化上传

```bash
curl -X POST http://localhost:8080/api/file/init \
  -H "Content-Type: application/json" \
  -d '{"fileId":"test_file_001"}'
```

#### 2. 上传分片

```bash
# 假设有一个10MB的文件，分成2个5MB的分片
# 上传第一个分片
curl -X POST http://localhost:8080/api/file/upload/chunk \
  -F "file=@chunk_0.dat" \
  -F "fileId=test_file_001" \
  -F "fileName=test.zip" \
  -F "chunkIndex=0" \
  -F "totalChunks=2" \
  -F "chunkMd5=d41d8cd98f00b204e9800998ecf8427e"
```

#### 3. 查询已上传分片

```bash
curl http://localhost:8080/api/file/chunks/test_file_001
```

#### 4. 合并文件

```bash
curl -X POST http://localhost:8080/api/file/merge \
  -H "Content-Type: application/json" \
  -d '{
    "fileId":"test_file_001",
    "fileName":"test.zip",
    "totalChunks":2
  }'
```

#### 5. 下载文件

```bash
curl -O http://localhost:8080/api/file/download/test_file_001/test.zip
```

#### 6. 断点续传下载

```bash
# 下载前1024字节
curl -H "Range: bytes=0-1023" \
  -o test_partial.zip \
  http://localhost:8080/api/file/download/test_file_001/test.zip
```

## 常见问题排查

### 问题1：端口被占用

**错误信息**: `Port 8080 was already in use`

**解决方案**: 
- 修改 `application.yml` 中的 `server.port` 为其他端口
- 或者关闭占用8080端口的程序

### 问题2：文件大小超限

**错误信息**: `Maximum upload size exceeded`

**解决方案**: 
修改 `application.yml` 中的配置：
```yaml
spring:
  servlet:
    multipart:
      max-file-size: 200MB
      max-request-size: 200MB
```

### 问题3：MD5校验失败

**可能原因**:
- 网络传输过程中数据损坏
- 前端计算的MD5与后端不一致

**解决方案**:
- 检查网络连接
- 确认前后端MD5计算算法一致
- 查看日志中的详细错误信息

### 问题4：找不到文件

**错误信息**: `文件不存在`

**可能原因**:
- fileId或fileName输入错误
- 文件已被删除
- 文件还未合并完成

**解决方案**:
- 检查输入的fileId和fileName是否正确
- 查看 `uploads/merged` 目录确认文件是否存在

## 性能测试

### 测试不同大小的文件

1. **小文件** (< 10MB)
   - 应该只有1-2个分片
   - 上传速度很快

2. **中等文件** (10-100MB)
   - 多个分片
   - 可以明显看到分片上传过程

3. **大文件** (> 100MB)
   - 需要调整配置文件中的大小限制
   - 建议使用断点续传功能

### 并发测试

可以同时打开多个浏览器窗口，上传不同的文件，测试系统的并发处理能力。

## 下一步

- 查看 [README.md](README.md) 了解详细的API文档
- 查看 [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md) 了解项目结构
- 根据实际需求定制开发
- 添加用户认证、权限控制等功能
- 集成云存储服务（OSS、S3等）

## 技术支持

如有问题，请查看：
1. 控制台日志输出
2. 前端页面的日志区域
3. `uploads` 目录下的文件状态

祝使用愉快！🎉
