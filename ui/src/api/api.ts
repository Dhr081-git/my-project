import { get, post, put, patch, del, BASE_URL } from "./http.ts";
import type { ChatMessageVO, MessageType } from "../types";

export interface ChatOptions {
  temperature?: number;
  topP?: number;
  messageLength?: number;
}

export type ModelType = "deepseek-chat" | "glm-4.6";

export interface CreateAgentRequest {
  name: string;
  description?: string;
  systemPrompt?: string;
  model: ModelType;
  allowedTools?: string[];
  allowedKbs?: string[];
  chatOptions?: ChatOptions;
}

export interface UpdateAgentRequest {
  name?: string;
  description?: string;
  systemPrompt?: string;
  model?: ModelType;
  allowedTools?: string[];
  allowedKbs?: string[];
  chatOptions?: ChatOptions;
}

export interface CreateAgentResponse {
  agentId: string;
}

export interface AgentVO {
  id: string;
  name: string;
  description?: string;
  systemPrompt?: string;
  model: ModelType;
  allowedTools?: string[];
  allowedKbs?: string[];
  chatOptions?: ChatOptions;
  createdAt?: string;
  updatedAt?: string;
}

export interface GetAgentsResponse {
  agents: AgentVO[];
}

export async function getAgents(): Promise<GetAgentsResponse> {
  return get<GetAgentsResponse>("/agents");
}

export async function createAgent(
  request: CreateAgentRequest,
): Promise<CreateAgentResponse> {
  return post<CreateAgentResponse>("/agents", request);
}

export async function deleteAgent(agentId: string): Promise<void> {
  return del<void>(`/agents/${agentId}`);
}

export async function updateAgent(
  agentId: string,
  request: UpdateAgentRequest,
): Promise<void> {
  return patch<void>(`/agents/${agentId}`, request);
}

export interface CreateChatSessionRequest {
  agentId: string;
  title?: string;
}

export interface CreateChatSessionResponse {
  chatSessionId: string;
}

export async function createChatSession(
  request: CreateChatSessionRequest,
): Promise<CreateChatSessionResponse> {
  return post<CreateChatSessionResponse>("/chat-sessions", request);
}

export interface ChatSessionVO {
  id: string;
  agentId: string;
  title?: string;
}

export interface GetChatSessionsResponse {
  chatSessions: ChatSessionVO[];
}

export interface GetChatSessionResponse {
  chatSession: ChatSessionVO;
}

export interface UpdateChatSessionRequest {
  title?: string;
}

export async function getChatSessions(): Promise<GetChatSessionsResponse> {
  return get<GetChatSessionsResponse>("/chat-sessions");
}

export async function getChatSession(
  chatSessionId: string,
): Promise<GetChatSessionResponse> {
  return get<GetChatSessionResponse>(`/chat-sessions/${chatSessionId}`);
}

export async function getChatSessionsByAgentId(
  agentId: string,
): Promise<GetChatSessionsResponse> {
  return get<GetChatSessionsResponse>(`/chat-sessions/agent/${agentId}`);
}

export async function updateChatSession(
  chatSessionId: string,
  request: UpdateChatSessionRequest,
): Promise<void> {
  return patch<void>(`/chat-sessions/${chatSessionId}`, request);
}

export async function deleteChatSession(chatSessionId: string): Promise<void> {
  return del<void>(`/chat-sessions/${chatSessionId}`);
}

export interface MetaData {
  [key: string]: unknown;
}

export interface GetChatMessagesResponse {
  chatMessages: ChatMessageVO[];
}

export interface CreateChatMessageRequest {
  agentId: string;
  sessionId: string;
  role: MessageType;
  content: string;
  metadata?: MetaData;
}

export interface CreateChatMessageResponse {
  chatMessageId: string;
}

export interface UpdateChatMessageRequest {
  content?: string;
  metadata?: MetaData;
}

export async function getChatMessagesBySessionId(
  sessionId: string,
): Promise<GetChatMessagesResponse> {
  return get<GetChatMessagesResponse>(`/chat-messages/session/${sessionId}`);
}

export async function createChatMessage(
  request: CreateChatMessageRequest,
): Promise<CreateChatMessageResponse> {
  return post<CreateChatMessageResponse>("/chat-messages", request);
}

export async function updateChatMessage(
  chatMessageId: string,
  request: UpdateChatMessageRequest,
): Promise<void> {
  return patch<void>(`/chat-messages/${chatMessageId}`, request);
}

export async function deleteChatMessage(chatMessageId: string): Promise<void> {
  return del<void>(`/chat-messages/${chatMessageId}`);
}

export interface KnowledgeBaseVO {
  id: string;
  name: string;
  description?: string;
}

export interface CreateKnowledgeBaseRequest {
  name: string;
  description?: string;
}

export interface UpdateKnowledgeBaseRequest {
  name?: string;
  description?: string;
}

export interface GetKnowledgeBasesResponse {
  knowledgeBases: KnowledgeBaseVO[];
}

export interface CreateKnowledgeBaseResponse {
  knowledgeBaseId: string;
}

export async function getKnowledgeBases(): Promise<GetKnowledgeBasesResponse> {
  return get<GetKnowledgeBasesResponse>("/knowledge-bases");
}

export async function createKnowledgeBase(
  request: CreateKnowledgeBaseRequest,
): Promise<CreateKnowledgeBaseResponse> {
  return post<CreateKnowledgeBaseResponse>("/knowledge-bases", request);
}

export async function deleteKnowledgeBase(
  knowledgeBaseId: string,
): Promise<void> {
  return del<void>(`/knowledge-bases/${knowledgeBaseId}`);
}

export async function updateKnowledgeBase(
  knowledgeBaseId: string,
  request: UpdateKnowledgeBaseRequest,
): Promise<void> {
  return patch<void>(`/knowledge-bases/${knowledgeBaseId}`, request);
}

export interface DocumentVO {
  id: string;
  kbId: string;
  filename: string;
  filetype: string;
  size: number;
}

export interface GetDocumentsResponse {
  documents: DocumentVO[];
}

export interface CreateDocumentResponse {
  documentId: string;
}

export async function getDocumentsByKbId(
  kbId: string,
): Promise<GetDocumentsResponse> {
  return get<GetDocumentsResponse>(`/documents/kb/${kbId}`);
}

export async function uploadDocument(
  kbId: string,
  file: File,
): Promise<CreateDocumentResponse> {
  const formData = new FormData();
  formData.append("kbId", kbId);
  formData.append("file", file);

  const response = await fetch(`${BASE_URL}/documents/upload`, {
    method: "POST",
    body: formData,
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  const apiResponse = await response.json();
  if (apiResponse.code !== 200) {
    throw new Error(apiResponse.message || "上传失败");
  }

  return apiResponse.data;
}

export async function deleteDocument(documentId: string): Promise<void> {
  return del<void>(`/documents/${documentId}`);
}

export interface UploadMeetingAudioResponse {
  taskId: string;
  title: string;
  audioFileName: string;
  audioFormat: string;
  audioSize: number;
  status: string;
  createdAt: string;
}

export interface TriggerMeetingSummaryResponse {
  taskId: string;
  status: string;
  jobId: string;
  triggeredAt: string;
}

export interface MeetingTaskHistoryItem {
  taskId: string;
  title: string;
  status: string;
  createdAt: string;
  updatedAt: string;
  hasGeneratedSummary: boolean;
}

export interface GetMeetingTaskHistoryResponse {
  page: number;
  size: number;
  total: number;
  records: MeetingTaskHistoryItem[];
}

export interface EmailRecordItem {
  id: string;
  recipients: string;
  cc?: string;
  subject: string;
  sendStatus: string;
  errorMessage?: string;
  sentAt?: string;
  createdAt: string;
}

export interface MeetingTaskDetailResponse {
  taskId: string;
  title: string;
  status: string;
  audioFilePath: string;
  audioFormat: string;
  audioSize: number;
  transcriptText?: string;
  generatedSummary?: string;
  editedSummary?: string;
  failReason?: string;
  createdAt: string;
  updatedAt: string;
  emailRecords: EmailRecordItem[];
}

export interface UpdateMeetingSummaryResponse {
  taskId: string;
  status: string;
  updatedAt: string;
}

export interface SendMeetingEmailRequest {
  recipients: string[];
  cc?: string[];
  subject: string;
  content?: string;
}

export interface SendMeetingEmailResponse {
  emailRecordId: string;
  taskId: string;
  sendStatus: string;
  sentAt?: string;
}

export async function uploadMeetingAudio(
  title: string,
  file: File,
): Promise<UploadMeetingAudioResponse> {
  const formData = new FormData();
  formData.append("title", title);
  formData.append("audioFile", file);

  const response = await fetch(`${BASE_URL}/meeting-tasks`, {
    method: "POST",
    body: formData,
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  const apiResponse = await response.json();
  if (apiResponse.code !== 200) {
    throw new Error(apiResponse.message || "上传失败");
  }

  return apiResponse.data;
}

export async function triggerMeetingSummary(
  taskId: string,
  language = "zh-CN",
): Promise<TriggerMeetingSummaryResponse> {
  return post<TriggerMeetingSummaryResponse>(
    `/meeting-tasks/${taskId}/generate-summary`,
    { language },
  );
}

export async function getMeetingTaskHistory(params?: {
  page?: number;
  size?: number;
  status?: string;
  keyword?: string;
}): Promise<GetMeetingTaskHistoryResponse> {
  return get<GetMeetingTaskHistoryResponse>("/meeting-tasks", params);
}

export async function getMeetingTaskDetail(
  taskId: string,
): Promise<MeetingTaskDetailResponse> {
  return get<MeetingTaskDetailResponse>(`/meeting-tasks/${taskId}`);
}

export async function updateMeetingSummary(
  taskId: string,
  payload: { title: string; content: string },
): Promise<UpdateMeetingSummaryResponse> {
  return put<UpdateMeetingSummaryResponse>(`/meeting-tasks/${taskId}/summary`, payload);
}

export async function sendMeetingSummaryEmail(
  taskId: string,
  payload: SendMeetingEmailRequest,
): Promise<SendMeetingEmailResponse> {
  return post<SendMeetingEmailResponse>(`/meeting-tasks/${taskId}/emails`, payload);
}

export async function deleteMeetingTask(taskId: string): Promise<void> {
  return del<void>(`/meeting-tasks/${taskId}`);
}

export type ToolType = "FIXED" | "OPTIONAL";

export interface ToolVO {
  name: string;
  description: string;
  type: ToolType;
}

export interface GetOptionalToolsResponse {
  tools: ToolVO[];
}

export async function getOptionalTools(): Promise<GetOptionalToolsResponse> {
  const tools = await get<ToolVO[]>("/tools");
  return { tools };
}
