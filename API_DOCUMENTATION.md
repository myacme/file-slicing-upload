# 大文件切片上传下载系统 - API接口文档

## 文档说明

- **基础URL**: `http://localhost:8080/api/file`
- **数据格式**: JSON
- **字符编码**: UTF-8
- **认证方式**: 暂无（生产环境建议添加）

---

## 通用响应格式

所有接口均返回统一的JSON格式：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

### 响应字段说明

| 字段 | 类型 | 说明 |
|------|------|------|
| code | Integer | 响应状态码，200表示成功，500表示失败 |
| message | String | 响应消息描述 |
| data | Object | 响应数据，可能为null、对象或数组 |

---

## 接口列表

### 1. 初始化上传任务

创建一个新的文件上传任务，生成分片存储目录。

#### 基本信息

- **接口地址**: `/init`
- **请求方式**: `POST`
- **Content-Type**: `application/json`

#### 请求参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| fileId | String | 是 | 文件唯一标识，建议使用时间戳+随机数生成 |

#### 请求示例

```json
{
  "fileId": "file_1715432100_abc123"
}
```

#### 响应示例

**成功响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "fileId": "file_1715432100_abc123",
    "chunkSize": 5242880
  }
}
```

**响应字段说明**:

| 字段 | 类型 | 说明 |
|------|------|------|
| fileId | String | 文件唯一标识 |
| chunkSize | Long | 建议的分片大小（字节），默认5MB |

#### 使用场景

在开始上传文件之前调用，用于初始化上传环境。

#### 注意事项

- fileId必须全局唯一，建议使用格式：`file_{timestamp}_{random}`
- 同一个fileId可以多次调用，不会覆盖已上传的分片
- 建议在页面加载时或选择文件后立即调用

---

### 2. 上传文件分片

上传单个文件分片，并进行MD5校验。

#### 基本信息

- **接口地址**: `/upload/chunk`
- **请求方式**: `POST`
- **Content-Type**: `multipart/form-data`

#### 请求参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| file | File | 是 | 分片文件二进制数据 |
| fileId | String | 是 | 文件唯一标识 |
| fileName | String | 是 | 原始文件名（包含扩展名） |
| chunkIndex | Integer | 是 | 当前分片索引，从0开始 |
| totalChunks | Integer | 是 | 总分片数量 |
| chunkMd5 | String | 是 | 当前分片的MD5值（32位小写十六进制） |
| fileMd5 | String | 否 | 整个文件的MD5值，可在最后一个分片上传时提供 |

#### 请求示例（JavaScript）

```javascript
const formData = new FormData();
formData.append('file', chunkBlob);
formData.append('fileId', 'file_1715432100_abc123');
formData.append('fileName', 'test.zip');
formData.append('chunkIndex', 0);
formData.append('totalChunks', 10);
formData.append('chunkMd5', 'd41d8cd98f00b204e9800998ecf8427e');

fetch('/api/file/upload/chunk', {
  method: 'POST',
  body: formData
});
```

#### 响应示例

**成功响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": null
}
```

**失败响应**:
```json
{
  "code": 500,
  "message": "分片MD5校验失败，期望: d41d8cd98f00b204e9800998ecf8427e, 实际: abc123...",
  "data": null
}
```

#### 使用场景

将大文件切分成多个分片后，逐个或并发上传到服务器。

#### 注意事项

- 分片索引从0开始，例如：0, 1, 2, ..., totalChunks-1
- chunkMd5必须由前端计算，后端会重新计算并校验
- 如果MD5校验失败，该分片会被删除，需要重新上传
- 支持并发上传多个分片，但要注意浏览器并发限制（通常6-8个）
- 建议的分片大小：1MB - 10MB，根据网络状况调整

#### MD5计算方法（JavaScript）

```javascript
async function calculateMd5(blob) {
  const arrayBuffer = await blob.arrayBuffer();
  const hashBuffer = await crypto.subtle.digest('MD5', arrayBuffer);
  const hashArray = Array.from(new Uint8Array(hashBuffer));
  return hashArray.map(b => b.toString(16).padStart(2, '0')).join('');
}
```

---

### 3. 查询已上传的分片

查询指定文件已上传成功的分片索引列表，用于断点续传。

#### 基本信息

- **接口地址**: `/chunks/{fileId}`
- **请求方式**: `GET`

#### 路径参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| fileId | String | 是 | 文件唯一标识 |

#### 请求示例

```
GET /api/file/chunks/file_1715432100_abc123
```

#### 响应示例

**成功响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": [0, 1, 2, 4, 5]
}
```

**无分片响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": []
}
```

#### 响应字段说明

| 字段 | 类型 | 说明 |
|------|------|------|
| data | Array<Integer> | 已上传的分片索引列表，按升序排列 |

#### 使用场景

- 上传中断后恢复上传时，先查询已上传的分片
- 跳过已上传的分片，只上传未完成的分片
- 实现断点续传功能

#### 注意事项

- 如果fileId不存在或没有上传任何分片，返回空数组
- 返回的索引已经排序，可以直接使用
- 建议在开始上传前和上传中断后调用此接口

---

### 4. 合并文件分片

将所有上传成功的分片合并成完整的文件，并进行MD5校验。

#### 基本信息

- **接口地址**: `/merge`
- **请求方式**: `POST`
- **Content-Type**: `application/json`

#### 请求参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| fileId | String | 是 | 文件唯一标识 |
| fileName | String | 是 | 原始文件名（包含扩展名） |
| totalChunks | Integer | 是 | 总分片数量 |
| fileMd5 | String | 否 | 整个文件的MD5值，用于校验合并后的文件 |

#### 请求示例

```json
{
  "fileId": "file_1715432100_abc123",
  "fileName": "test.zip",
  "totalChunks": 10,
  "fileMd5": "5d41402abc4b2a76b9719d911017c592"
}
```

#### 响应示例

**成功响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "fileId": "file_1715432100_abc123",
    "fileName": "test.zip",
    "fileSize": 52428800,
    "md5": "5d41402abc4b2a76b9719d911017c592"
  }
}
```

**失败响应**:
```json
{
  "code": 500,
  "message": "分片文件数量不匹配，期望: 10, 实际: 8",
  "data": null
}
```

#### 响应字段说明

| 字段 | 类型 | 说明 |
|------|------|------|
| fileId | String | 文件唯一标识 |
| fileName | String | 文件名 |
| fileSize | Long | 文件大小（字节） |
| md5 | String | 合并后文件的MD5值 |

#### 使用场景

所有分片上传完成后，调用此接口将分片合并成完整文件。

#### 注意事项

- 合并前会检查分片数量是否与totalChunks一致
- 如果提供了fileMd5，会校验合并后文件的MD5值
- 合并成功后，分片文件会被自动删除
- 合并后的文件存储在：`uploads/merged/{fileId}_{fileName}`
- 合并过程可能需要较长时间，建议设置合理的超时时间
- 如果合并失败，分片文件不会被删除，可以重试

---

### 5. 获取文件信息

获取已合并文件的详细信息，包括文件大小和MD5值。

#### 基本信息

- **接口地址**: `/info/{fileId}/{fileName}`
- **请求方式**: `GET`

#### 路径参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| fileId | String | 是 | 文件唯一标识 |
| fileName | String | 是 | 文件名（包含扩展名） |

#### 请求示例

```
GET /api/file/info/file_1715432100_abc123/test.zip
```

#### 响应示例

**成功响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "fileId": "file_1715432100_abc123",
    "fileName": "test.zip",
    "fileSize": 52428800,
    "md5": "5d41402abc4b2a76b9719d911017c592",
    "supportRange": true
  }
}
```

**失败响应**:
```json
{
  "code": 500,
  "message": "文件不存在",
  "data": null
}
```

#### 响应字段说明

| 字段 | 类型 | 说明 |
|------|------|------|
| fileId | String | 文件唯一标识 |
| fileName | String | 文件名 |
| fileSize | Long | 文件大小（字节） |
| md5 | String | 文件MD5值 |
| supportRange | Boolean | 是否支持断点续传（固定为true） |

#### 使用场景

- 下载前获取文件信息
- 验证文件完整性
- 显示文件详情给用户

#### 注意事项

- 文件必须先合并完成才能查询信息
- 文件名需要进行URL编码（如果包含特殊字符）

---

### 6. 下载文件

下载已合并的完整文件，支持HTTP Range协议的断点续传。

#### 基本信息

- **接口地址**: `/download/{fileId}/{fileName}`
- **请求方式**: `GET`

#### 路径参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| fileId | String | 是 | 文件唯一标识 |
| fileName | String | 是 | 文件名（包含扩展名） |

#### 请求头参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| Range | String | 否 | 下载范围，格式：`bytes=start-end` |

#### 请求示例

**完整下载**:
```
GET /api/file/download/file_1715432100_abc123/test.zip
```

**断点续传（下载前1MB）**:
```
GET /api/file/download/file_1715432100_abc123/test.zip
Range: bytes=0-1048575
```

**断点续传（从1MB到结尾）**:
```
GET /api/file/download/file_1715432100_abc123/test.zip
Range: bytes=1048576-
```

#### 响应示例

**完整下载响应（HTTP 200）**:
```
Status: 200 OK
Content-Type: application/octet-stream
Content-Disposition: attachment; filename="test.zip"
Content-Length: 52428800
Accept-Ranges: bytes

(binary file content)
```

**部分下载响应（HTTP 206）**:
```
Status: 206 Partial Content
Content-Type: application/octet-stream
Content-Disposition: attachment; filename="test.zip"
Content-Length: 1048576
Content-Range: bytes 0-1048575/52428800
Accept-Ranges: bytes

(binary file content)
```

**文件不存在（HTTP 404）**:
```
Status: 404 Not Found
```

**范围无效（HTTP 416）**:
```
Status: 416 Range Not Satisfiable
Content-Range: bytes */52428800
```

#### 响应头说明

| 响应头 | 说明 |
|--------|------|
| Content-Type | 固定为 `application/octet-stream` |
| Content-Disposition | 附件下载，包含文件名 |
| Content-Length | 返回内容的长度（字节） |
| Content-Range | 仅在部分下载时返回，格式：`bytes start-end/total` |
| Accept-Ranges | 固定为 `bytes`，表示支持范围请求 |

#### 使用场景

- 下载已上传的完整文件
- 实现断点续传下载
- 多线程下载加速

#### 注意事项

- 文件必须先合并完成才能下载
- 文件名会自动进行URL编码
- 支持HTTP Range协议，可以实现断点续传
- 如果请求的范围无效，返回416状态码
- 建议在下载大文件时使用断点续传，提高稳定性

#### JavaScript下载示例

```javascript
// 完整下载
window.location.href = '/api/file/download/file_1715432100_abc123/test.zip';

// 断点续传下载
async function downloadWithResume(fileId, fileName, startByte) {
  const response = await fetch(`/api/file/download/${fileId}/${fileName}`, {
    headers: {
      'Range': `bytes=${startByte}-`
    }
  });
  
  if (response.status === 206) {
    const blob = await response.blob();
    // 处理下载的数据
  }
}
```

---

## 错误码说明

| 错误码 | 说明 | 解决方案 |
|--------|------|----------|
| 200 | 请求成功 | - |
| 404 | 文件不存在 | 检查fileId和fileName是否正确 |
| 416 | 请求范围无效 | 检查Range头的格式和范围 |
| 500 | 服务器内部错误 | 查看具体错误消息，可能是MD5校验失败、分片缺失等 |

---

## 完整上传流程示例

### 流程图

```
1. 初始化上传 → 2. 计算分片 → 3. 上传分片 → 4. 合并文件 → 5. 下载文件
```

### 详细步骤

#### 步骤1：初始化上传

```javascript
const fileId = 'file_' + Date.now() + '_' + Math.random().toString(36).substr(2, 9);

await fetch('/api/file/init', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ fileId: fileId })
});
```

#### 步骤2：计算分片和MD5

```javascript
const CHUNK_SIZE = 5 * 1024 * 1024; // 5MB
const file = document.getElementById('fileInput').files[0];
const totalChunks = Math.ceil(file.size / CHUNK_SIZE);

for (let i = 0; i < totalChunks; i++) {
  const start = i * CHUNK_SIZE;
  const end = Math.min(start + CHUNK_SIZE, file.size);
  const chunk = file.slice(start, end);
  const chunkMd5 = await calculateMd5(chunk);
  
  // 保存分片信息
}
```

#### 步骤3：上传分片（支持断点续传）

```javascript
// 查询已上传的分片
const response = await fetch(`/api/file/chunks/${fileId}`);
const result = await response.json();
const uploadedChunks = result.data || [];

// 上传未完成的分片
for (let i = 0; i < totalChunks; i++) {
  if (uploadedChunks.includes(i)) {
    continue; // 跳过已上传的分片
  }
  
  const chunk = file.slice(i * CHUNK_SIZE, (i + 1) * CHUNK_SIZE);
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
```

#### 步骤4：合并文件

```javascript
const mergeResponse = await fetch('/api/file/merge', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    fileId: fileId,
    fileName: file.name,
    totalChunks: totalChunks,
    fileMd5: await calculateMd5(file) // 可选
  })
});

const mergeResult = await mergeResponse.json();
console.log('文件合并成功，MD5:', mergeResult.data.md5);
```

#### 步骤5：下载文件

```javascript
// 获取文件信息
const infoResponse = await fetch(`/api/file/info/${fileId}/${file.name}`);
const infoResult = await infoResponse.json();
console.log('文件大小:', infoResult.data.fileSize);
console.log('文件MD5:', infoResult.data.md5);

// 下载文件
window.location.href = `/api/file/download/${fileId}/${file.name}`;
```

---

## 性能优化建议

### 1. 并发上传

```javascript
// 同时上传3个分片
const concurrency = 3;
for (let i = 0; i < totalChunks; i += concurrency) {
  const promises = [];
  for (let j = 0; j < concurrency && i + j < totalChunks; j++) {
    promises.push(uploadChunk(i + j));
  }
  await Promise.all(promises);
}
```

### 2. 进度监控

```javascript
let uploadedCount = 0;
const progress = (uploadedCount / totalChunks) * 100;
document.getElementById('progressBar').style.width = progress + '%';
```

### 3. 错误重试

```javascript
async function uploadWithRetry(chunkIndex, maxRetries = 3) {
  for (let i = 0; i < maxRetries; i++) {
    try {
      await uploadChunk(chunkIndex);
      return;
    } catch (error) {
      if (i === maxRetries - 1) throw error;
      await new Promise(resolve => setTimeout(resolve, 1000 * (i + 1)));
    }
  }
}
```

---

## 安全建议

### 1. 文件类型校验

在前端和后端都应该校验文件类型：

```javascript
const allowedTypes = ['application/pdf', 'image/jpeg', 'video/mp4'];
if (!allowedTypes.includes(file.type)) {
  alert('不支持的文件类型');
  return;
}
```

### 2. 文件大小限制

```javascript
const MAX_SIZE = 100 * 1024 * 1024; // 100MB
if (file.size > MAX_SIZE) {
  alert('文件过大');
  return;
}
```

### 3. 用户认证

生产环境建议添加JWT或其他认证机制：

```java
@GetMapping("/download/{fileId}/{fileName}")
public ResponseEntity<Resource> downloadFile(
        @PathVariable String fileId,
        @PathVariable String fileName,
        @AuthenticationPrincipal User user) {
    // 验证用户权限
}
```

### 4. 防病毒扫描

集成杀毒软件API，在文件合并后进行扫描。

---

## 常见问题FAQ

### Q1: 如何处理超大文件（>1GB）？

**A**: 
- 增加分片大小到10MB或更大
- 使用并发上传提高效率
- 考虑使用Web Workers在后台计算MD5
- 确保服务器有足够的存储空间

### Q2: 上传中断后如何恢复？

**A**:
1. 刷新页面后重新选择同一个文件
2. 调用 `/chunks/{fileId}` 查询已上传的分片
3. 跳过已上传的分片，继续上传剩余分片
4. 最后调用 `/merge` 合并文件

### Q3: 如何优化上传速度？

**A**:
- 调整分片大小（网络好时用大分片，网络差时用小分片）
- 使用并发上传（3-5个并发）
- 启用HTTP/2
- 使用CDN加速
- 压缩文件后再上传

### Q4: MD5计算很慢怎么办？

**A**:
- 使用Web Workers在后台线程计算
- 只对关键文件进行MD5校验
- 使用更快的哈希算法（如SHA-256）
- 缓存已计算的MD5值

### Q5: 如何清理过期文件？

**A**:
编写定时任务定期清理：

```java
@Scheduled(cron = "0 0 2 * * ?") // 每天凌晨2点执行
public void cleanupExpiredFiles() {
    File mergedDir = new File(mergedPath);
    File[] files = mergedDir.listFiles();
    if (files != null) {
        long now = System.currentTimeMillis();
        long expireTime = 7 * 24 * 60 * 60 * 1000L; // 7天
        
        for (File file : files) {
            if (now - file.lastModified() > expireTime) {
                file.delete();
            }
        }
    }
}
```

---

## 版本历史

| 版本 | 日期 | 更新内容 |
|------|------|----------|
| v1.0 | 2024-05-11 | 初始版本，包含基本上传下载功能 |

---

## 联系方式

如有问题或建议，请联系开发团队。

---

**文档生成时间**: 2024-05-11  
**文档版本**: v1.0
