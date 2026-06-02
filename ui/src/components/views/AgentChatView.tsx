import React, { useCallback, useEffect, useRef, useState } from "react";
import { useParams, useNavigate, useLocation } from "react-router-dom";
import { message as antdMessage } from "antd";
import AgentChatHistory from "./agentChatView/AgentChatHistory.tsx";
import AgentChatInput from "./agentChatView/AgentChatInput.tsx";
import {
  createChatMessage,
  createChatSession,
  getChatMessagesBySessionId,
  getChatSession,
} from "../../api/api.ts";
import { useAgents } from "../../hooks/useAgents.ts";
import { useChatSessions } from "../../hooks/useChatSessions.ts";
import EmptyAgentChatView from "./agentChatView/EmptyAgentChatView.tsx";
import type { ChatMessageVO, SseMessage, SseMessageType } from "../../types";

const AgentChatView: React.FC = () => {
  const { chatSessionId } = useParams<{ chatSessionId: string }>();
  const navigate = useNavigate();
  const { state } = useLocation() as {
    state?: { init?: boolean; initMessage?: string; agentId?: string };
  };
  const [loading, setLoading] = useState(false);
  const { agents } = useAgents();
  const { refreshChatSessions } = useChatSessions();

  const [messages, setMessages] = useState<ChatMessageVO[]>([]);
  const [streamingAssistantMessageId, setStreamingAssistantMessageId] =
    useState<string | undefined>(undefined);

  const addOrAppendStreamMessage = useCallback((message: ChatMessageVO) => {
    setMessages((prevMessages) => {
      const idx = prevMessages.findIndex((item) => item.id === message.id);
      if (idx < 0) {
        return [...prevMessages, message];
      }

      const existing = prevMessages[idx];
      const nextContent = `${existing.content ?? ""}${message.content ?? ""}`;
      const next = {
        ...existing,
        ...message,
        content: nextContent,
        metadata: message.metadata ?? existing.metadata,
      };

      const copied = [...prevMessages];
      copied[idx] = next;
      return copied;
    });
  }, []);

  const [agentId, setAgentId] = useState<string>(state?.agentId ?? "");
  const didAutoSendRef = useRef(false);

  const getChatMessages = useCallback(async () => {
    if (!chatSessionId) {
      return;
    }
    const resp = await getChatMessagesBySessionId(chatSessionId);
    setMessages(resp.chatMessages);

    try {
      const sessionResp = await getChatSession(chatSessionId);
      setAgentId(sessionResp.chatSession.agentId ?? state?.agentId ?? "");
    } catch (error) {
      console.error("获取会话信息失败:", error);
      if (state?.agentId) {
        setAgentId(state.agentId);
      }
    }
  }, [chatSessionId, state?.agentId]);

  useEffect(() => {
    if (!chatSessionId) {
      return;
    }
    getChatMessages().then();
  }, [chatSessionId, getChatMessages]);

  const handleSendMessage = async (value: string | { text: string }) => {
    const message = typeof value === "string" ? value : value.text;

    if (!message || !message.trim()) return;

    if (!chatSessionId) {
      if (!agentId) {
        antdMessage.warning("请先创建一个智能体助手");
        return;
      }
      setLoading(true);
      try {
        const response = await createChatSession({
          agentId: agentId,
          title: message.slice(0, 20),
        });
        await refreshChatSessions();
        navigate(`/chat/${response.chatSessionId}`, {
          replace: true,
          state: {
            init: true,
            initMessage: message,
            agentId: agentId,
          },
        });
      } catch (error) {
        console.error("创建聊天会话失败:", error);
        antdMessage.error("创建聊天会话失败，请重试");
      } finally {
        setLoading(false);
      }
    } else {
      const currentAgentId = (agentId ?? state?.agentId ?? "").trim();
      setIsAssistantTyping(true);
      setStreamingAssistantMessageId(undefined);
      if (state?.init) {
        await createChatMessage({
          agentId: currentAgentId,
          sessionId: chatSessionId,
          role: "user",
          content: state.initMessage ?? "",
        });
      } else {
        await createChatMessage({
          agentId: currentAgentId,
          sessionId: chatSessionId,
          role: "user",
          content: message,
        });
      }
      await getChatMessages();
    }
  };

  useEffect(() => {
    didAutoSendRef.current = false;
  }, [chatSessionId]);

  useEffect(() => {
    if (!chatSessionId || !state?.init || !state?.initMessage) {
      return;
    }
    if (didAutoSendRef.current) {
      return;
    }

    didAutoSendRef.current = true;
    handleSendMessage(state.initMessage).catch((error) => {
      didAutoSendRef.current = false;
      console.error("自动发送首条消息失败:", error);
      antdMessage.error("发送消息失败，请重试");
    });
  }, [chatSessionId, state?.init, state?.initMessage]);

  const [displayAgentStatus, setDisplayAgentStatus] = useState<boolean>(false);
  const [agentStatusText, setAgentStatusText] = useState("");
  const [agentStatusType, setAgentStatusType] = useState<
    SseMessageType | undefined
  >(undefined);
  const [isAssistantTyping, setIsAssistantTyping] = useState(false);

  useEffect(() => {
    if (!chatSessionId) {
      return;
    }
    const es = new EventSource(
      `http://localhost:8080/sse/connect/${chatSessionId}`,
    );
    es.onmessage = (event) => {
      console.log("Received message:", event.data);
    };
    es.onerror = (error) => {
      console.error("SSE error:", error);
    };

    es.addEventListener("message", (event) => {
      const message = JSON.parse(event.data) as SseMessage;
      if (message.type === "AI_GENERATED_CONTENT") {
        setDisplayAgentStatus(false);
        setAgentStatusText("");
        setAgentStatusType(undefined);

        const aiMessage = message.payload.message;
        if (aiMessage.role === "assistant") {
          addOrAppendStreamMessage(aiMessage);
          setStreamingAssistantMessageId(aiMessage.id);
        } else {
          setMessages((prevMessages) => [...prevMessages, aiMessage]);
        }

        if (message.payload.done) {
          setIsAssistantTyping(false);
          setStreamingAssistantMessageId(undefined);
        } else {
          setIsAssistantTyping(true);
        }
      } else if (message.type === "AI_PLANNING") {
        setIsAssistantTyping(true);
        setDisplayAgentStatus(true);
        setAgentStatusText(message.payload.statusText);
        setAgentStatusType("AI_PLANNING");
      } else if (message.type === "AI_THINKING") {
        setIsAssistantTyping(true);
        setDisplayAgentStatus(true);
        setAgentStatusText(message.payload.statusText);
        setAgentStatusType("AI_THINKING");
      } else if (message.type === "AI_EXECUTING") {
        setIsAssistantTyping(true);
        setDisplayAgentStatus(true);
        setAgentStatusText(message.payload.statusText);
        setAgentStatusType("AI_EXECUTING");
      } else if (message.type === "AI_DONE") {
        setIsAssistantTyping(false);
        setDisplayAgentStatus(false);
        setAgentStatusText("");
        setAgentStatusType(undefined);
        setStreamingAssistantMessageId(undefined);
      }
    });

    es.addEventListener("init", (event) => {
      console.log("Received init message:", event.data);
    });

    return () => {
      console.log("Closing SSE connection.");
      es.close();
    };
  }, [addOrAppendStreamMessage, chatSessionId]);

  if (!chatSessionId) {
    return (
      <EmptyAgentChatView
        agents={agents}
        loading={loading}
        handleSendMessage={handleSendMessage}
      />
    );
  }

  return (
    <div className="flex flex-col h-full">
      <AgentChatHistory
        messages={messages}
        displayAgentStatus={displayAgentStatus}
        agentStatusText={agentStatusText}
        agentStatusType={agentStatusType}
        isAssistantTyping={isAssistantTyping}
        streamingAssistantMessageId={streamingAssistantMessageId}
      />
      <div className="border-t border-gray-200 p-4 bg-white">
        <AgentChatInput onSend={handleSendMessage} />
      </div>
    </div>
  );
};

export default AgentChatView;
