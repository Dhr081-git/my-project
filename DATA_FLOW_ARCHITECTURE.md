# JChatMind 项目数据流架构

## 1. 整体架构概览

JChatMind 是一个基于 Spring Boot 的智能聊天系统，集成了 RAG (Retrieval-Augmented Generation) 技术，实现了文档管理、知识库管理、聊天会话管理等功能。

```mermaid
flowchart TD
    subgraph 前端层
        A[用户界面] -->|HTTP请求| B[REST API]
    end

    subgraph 控制器层
        B --> C[ChatMessageController]
        B --> D[DocumentController]
        B --> E[KnowledgeBaseController]
        B --> F[AgentController]
    end

    subgraph 服务层
        C --> G[ChatMessageFacadeService]
        D --> H[DocumentFacadeService]
        E --> I[KnowledgeBaseFacadeService]
        F --> J[AgentFacadeService]
        G --> K[RagService]
        H --> K
        H --> L[DocumentStorageService]
        H --> M[MarkdownParserService]
    end

    subgraph 数据访问层
        G --> N[ChatMessageMapper]
        H --> O[DocumentMapper]
        H --> P[ChunkBgeM3Mapper]
        I --> Q[KnowledgeBaseMapper]
        J --> R[AgentMapper]
        K --> P
    end

    subgraph 存储层
        N --> S[数据库]
        O --> S
        P --> S
        Q --> S
        R --> S
        L --> T[文件系统]
        K --> U[本地模型服务]
    end
```

## 2. 核心数据流程

### 2.1 文档上传与处理流程

**数据路径**：用户上传文档 → DocumentController → DocumentFacadeService → DocumentStorageService → MarkdownParserService → RagService → ChunkBgeM3Mapper → 数据库

**详细步骤**：
1. **文档上传**：用户通过前端界面上传文档文件
2. **控制器处理**：DocumentController 接收文件上传请求
3. **服务处理**：DocumentFacadeService 处理上传逻辑
   - 创建文档记录并存储到数据库
   - 通过 DocumentStorageService 保存文件到文件系统
   - 提取文件类型，对于 Markdown 文件进行特殊处理
4. **文档解析**：MarkdownParserService 解析 Markdown 文件，提取章节
5. **向量嵌入**：RagService 调用本地模型服务生成章节标题的向量嵌入
6. **存储向量**：将生成的向量和内容存储到 ChunkBgeM3 表中

**数据格式转换**：
- MultipartFile → DocumentDTO → Document 实体
- Markdown 文件 → MarkdownSection → ChunkBgeM3 实体
- 文本 → 向量嵌入 → PostgreSQL 向量格式

**异常处理**：
- 文件为空：抛出 BizException
- 文件保存失败：记录日志并抛出 BizException
- Markdown 解析失败：记录日志但不影响文档上传流程

### 2.2 聊天消息处理流程

**数据路径**：用户发送消息 → ChatMessageController → ChatMessageFacadeService → RagService → 本地模型服务 → 数据库

**详细步骤**：
1. **消息发送**：用户通过前端界面发送聊天消息
2. **控制器处理**：ChatMessageController 接收消息请求
3. **服务处理**：ChatMessageFacadeService 处理消息逻辑
4. **相关文档检索**：RagService 根据消息内容进行相似性搜索
   - 生成消息的向量嵌入
   - 在 ChunkBgeM3 表中进行相似性查询
   - 获取相关的文档片段
5. **生成回复**：将相关文档片段和用户消息一起发送给本地模型服务，生成回复
6. **存储消息**：将用户消息和模型回复存储到数据库

**数据格式转换**：
- CreateChatMessageRequest → ChatMessageDTO → ChatMessage 实体
- 文本消息 → 向量嵌入 → 相似度搜索结果

**异常处理**：
- 聊天会话不存在：抛出 BizException
- 消息处理失败：记录日志并抛出相应异常

### 2.3 知识库管理流程

**数据路径**：用户操作 → KnowledgeBaseController → KnowledgeBaseFacadeService → KnowledgeBaseMapper → 数据库

**详细步骤**：
1. **知识库操作**：用户通过前端界面创建、更新或删除知识库
2. **控制器处理**：KnowledgeBaseController 接收相应请求
3. **服务处理**：KnowledgeBaseFacadeService 处理知识库逻辑
4. **数据库操作**：KnowledgeBaseMapper 执行数据库 CRUD 操作

**数据格式转换**：
- CreateKnowledgeBaseRequest/UpdateKnowledgeBaseRequest → KnowledgeBaseDTO → KnowledgeBase 实体

**异常处理**：
- 知识库不存在：抛出 BizException
- 数据库操作失败：抛出 BizException

### 2.4 代理管理流程

**数据路径**：用户操作 → AgentController → AgentFacadeService → AgentMapper → 数据库

**详细步骤**：
1. **代理操作**：用户通过前端界面创建、更新或删除代理
2. **控制器处理**：AgentController 接收相应请求
3. **服务处理**：AgentFacadeService 处理代理逻辑
4. **数据库操作**：AgentMapper 执行数据库 CRUD 操作

**数据格式转换**：
- CreateAgentRequest/UpdateAgentRequest → AgentDTO → Agent 实体

**异常处理**：
- 代理不存在：抛出 BizException
- 数据库操作失败：抛出 BizException

## 3. 模块间数据传递方式

### 3.1 控制器与服务层
- **传递方式**：通过方法调用，传递请求对象或 ID
- **接口定义**：
  - 控制器方法接收 HTTP 请求，调用相应服务的方法
  - 服务方法返回响应对象，控制器封装为 ApiResponse 返回

### 3.2 服务层内部
- **传递方式**：通过方法调用，传递 DTO、实体或基本类型
- **接口定义**：
  - 服务方法接收业务参数，返回业务结果
  - 服务间通过依赖注入调用对方方法

### 3.3 服务层与数据访问层
- **传递方式**：通过方法调用，传递实体或查询参数
- **接口定义**：
  - Mapper 接口定义数据库操作方法
  - 服务调用 Mapper 方法执行数据库操作

### 3.4 服务层与外部服务
- **传递方式**：通过 HTTP 客户端调用
- **接口定义**：
  - RagService 通过 WebClient 调用本地模型服务的 API
  - 本地模型服务提供 /api/embeddings 等接口

## 4. 数据存储系统

### 4.1 关系型数据库
- **存储内容**：文档、知识库、聊天会话、代理等实体
- **表结构**：
  - document：存储文档基本信息
  - chunk_bge_m3：存储文档片段和向量嵌入
  - chat_session：存储聊天会话信息
  - chat_message：存储聊天消息
  - knowledge_base：存储知识库信息
  - agent：存储代理信息

### 4.2 文件系统
- **存储内容**：上传的文档文件
- **存储方式**：按知识库 ID 和文档 ID 组织存储路径

### 4.3 本地模型服务
- **功能**：提供向量嵌入生成和文本生成能力
- **接口**：
  - /api/embeddings：生成文本的向量嵌入
  - 其他模型接口：用于文本生成

## 5. 关键数据处理节点

### 5.1 RagService
- **核心功能**：
  - 生成文本的向量嵌入
  - 根据向量相似度搜索相关文档
- **处理逻辑**：
  - 调用本地模型服务生成向量嵌入
  - 将向量转换为 PostgreSQL 向量格式
  - 执行相似度搜索查询

### 5.2 DocumentFacadeService
- **核心功能**：
  - 管理文档的 CRUD 操作
  - 处理文档上传和解析
  - 生成文档片段的向量嵌入
- **处理逻辑**：
  - 保存上传的文档文件
  - 解析 Markdown 文档
  - 为文档片段生成向量嵌入
  - 存储文档和片段信息

### 5.3 ChatMessageFacadeService
- **核心功能**：
  - 管理聊天消息的 CRUD 操作
  - 处理用户消息和生成回复
- **处理逻辑**：
  - 接收用户消息
  - 检索相关文档
  - 调用模型生成回复
  - 存储聊天消息

## 6. 数据流异常处理机制

### 6.1 业务异常
- **处理方式**：使用自定义的 BizException 类
- **触发场景**：
  - 资源不存在（文档、知识库、代理等）
  - 操作失败（创建、更新、删除失败）
  - 输入参数错误

### 6.2 系统异常
- **处理方式**：记录日志并向上层抛出
- **触发场景**：
  - 数据库操作异常
  - 文件操作异常
  - 网络请求异常

### 6.3 异常响应
- **响应格式**：统一的 ApiResponse 格式
- **响应内容**：包含状态码、消息和数据

## 7. 数据格式转换

### 7.1 请求/响应转换
- **Request → DTO**：通过 Converter 类将请求对象转换为 DTO
- **DTO → Entity**：通过 Converter 类将 DTO 转换为实体
- **Entity → VO**：通过 Converter 类将实体转换为 VO（视图对象）
- **VO → Response**：将 VO 封装为响应对象

### 7.2 向量格式转换
- **文本 → 向量**：通过本地模型服务将文本转换为向量嵌入
- **向量 → PostgreSQL 格式**：将向量数组转换为 PostgreSQL 向量格式的字符串

### 7.3 JSON 序列化/反序列化
- **使用**：Jackson 库
- **应用场景**：
  - 实体的 metadata 字段存储为 JSON 字符串
  - 请求和响应的 JSON 处理

## 8. Agent 数据流

### 8.1 Agent 数据流整体架构

```mermaid
flowchart TD
    subgraph 前端层
        A[用户界面] -->|发送消息| B[ChatMessageController]
        Z[SSE 推送] -->|接收回复| A
    end

    subgraph 控制器层
        B -->|创建消息| C[ChatMessageFacadeService]
        B -->|创建Agent| D[JChatMindFactory]
    end

    subgraph 服务层
        C -->|存储消息| E[数据库]
        D -->|加载Agent配置| F[AgentMapper]
        D -->|加载聊天记忆| C
        D -->|加载知识库| G[KnowledgeBaseMapper]
        D -->|加载工具| H[ToolFacadeService]
        D -->|构建Agent| I[JChatMind]
        I -->|调用模型| J[ChatClient]
        I -->|执行工具| K[ToolCallingManager]
        I -->|保存消息| C
        I -->|推送消息| L[SseService]
    end

    subgraph 存储层
        F --> E
        G --> E
        C --> E
    end

    subgraph 外部服务
        J -->|API调用| M[本地模型服务]
    end

    L -->|SSE消息| Z
```

### 8.2 Agent 创建流程

**数据路径**：用户请求 → JChatMindFactory.create() → 加载Agent配置 → 加载聊天记忆 → 解析知识库 → 解析工具 → 构建JChatMind实例

**详细步骤**：
1. **加载Agent配置**
   - 通过`agentMapper.selectById(agentId)`从数据库加载Agent实体
   - 通过`agentConverter.toDTO(agent)`将实体转换为AgentDTO

2. **加载聊天记忆**
   - 通过`chatMessageFacadeService.getChatMessagesBySessionIdRecently()`获取最近的聊天消息
   - 将ChatMessageDTO转换为Message对象列表（SystemMessage、UserMessage、AssistantMessage、ToolResponseMessage）

3. **解析知识库**
   - 从AgentDTO中获取允许的知识库ID列表
   - 通过`knowledgeBaseMapper.selectByIdBatch()`加载知识库实体
   - 将实体转换为KnowledgeBaseDTO列表

4. **解析工具**
   - 获取固定工具和可选工具
   - 根据Agent配置过滤出允许的工具
   - 将工具转换为ToolCallback列表

5. **构建Agent运行时**
   - 创建JChatMind实例，传入所有必要参数
   - 初始化ChatMemory，添加系统提示词
   - 配置工具调用管理器

### 8.3 Agent 运行流程

**数据路径**：用户消息 → JChatMind.run() → 思考(think) → 执行(execute) → 保存消息 → SSE推送

**详细步骤**：
1. **思考阶段 (think)**
   - 构建包含聊天历史和系统提示的Prompt
   - 调用ChatClient获取模型响应
   - 处理AssistantMessage，提取工具调用
   - 保存AssistantMessage到数据库
   - 通过SSE推送给前端

2. **执行阶段 (execute)**
   - 如果有工具调用，执行工具
   - 处理ToolResponseMessage
   - 保存ToolResponseMessage到数据库
   - 通过SSE推送给前端
   - 检查是否需要终止任务

3. **循环执行**
   - 重复思考和执行步骤，直到任务完成或达到最大步数

### 8.4 关键Agent数据处理节点

#### 8.4.1 JChatMindFactory
- **核心功能**：创建和配置Agent实例
- **数据处理**：
  - 加载Agent配置和聊天记忆
  - 解析知识库和工具
  - 构建Agent运行时环境

#### 8.4.2 JChatMind
- **核心功能**：Agent的运行时实现
- **数据处理**：
  - 管理聊天记忆
  - 调用模型生成响应
  - 执行工具调用
  - 保存消息到数据库
  - 通过SSE推送消息

#### 8.4.3 ToolCallingManager
- **核心功能**：管理工具调用的执行
- **数据处理**：
  - 执行工具调用
  - 处理工具执行结果
  - 更新对话历史

#### 8.4.4 SseService
- **核心功能**：实时消息推送
- **数据处理**：
  - 将ChatMessageDTO转换为SseMessage
  - 通过SSE协议推送给前端

### 8.5 Agent 数据格式转换

#### 8.5.1 消息格式转换
- **ChatMessageDTO → Message**：
  - UserMessage：用户消息
  - AssistantMessage：AI回复，包含工具调用
  - ToolResponseMessage：工具执行结果
  - SystemMessage：系统提示

#### 8.5.2 工具调用格式
- **Tool → ToolCallback**：将工具转换为可执行的回调
- **ToolCall → ToolExecutionResult**：执行工具调用并获取结果

#### 8.5.3 推送格式
- **ChatMessageDTO → ChatMessageVO → SseMessage**：转换为前端可接收的格式

## 9. 总结

JChatMind 项目采用了分层架构设计，数据流程清晰，各模块职责明确。核心数据流包括文档上传与处理、聊天消息处理、知识库管理、代理管理和Agent运行流程。通过 RAG 技术和Agent架构，实现了基于文档的智能聊天功能。

系统使用 PostgreSQL 存储结构化数据和向量数据，使用文件系统存储原始文档，通过本地模型服务提供 AI 能力。异常处理机制完善，确保系统的稳定性和可靠性。

数据格式转换流程规范，通过 Converter 类实现不同数据模型之间的转换，保证数据的一致性和完整性。

通过本文档的数据流分析，您可以全面理解JChatMind项目的架构设计和数据流转过程，为后续的开发和维护提供参考。