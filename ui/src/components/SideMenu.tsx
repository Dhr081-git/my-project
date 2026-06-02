import React, { useState } from "react";
import { RobotOutlined, FileTextOutlined } from "@ant-design/icons";
import { Tabs, Button, type TabsProps } from "antd";
import { useNavigate } from "react-router-dom";
import AgentTabContent from "./tabs/AgentTabContent.tsx";
import AddAgentModal from "./modals/AddAgentModal.tsx";
import ChatTabContent from "./tabs/ChatTabContent.tsx";
import KnowledgeBaseTabContent from "./tabs/KnowledgeBaseTabContent.tsx";
import AddKnowledgeBaseModal from "./modals/AddKnowledgeBaseModal.tsx";
import { useAgents } from "../hooks/useAgents.ts";
import { useKnowledgeBases } from "../hooks/useKnowledgeBases.ts";

interface SideMenuProps {
  children?: React.ReactNode;
}

const SideMenu: React.FC<SideMenuProps> = () => {
  const navigate = useNavigate();

  const [isAddAgentModalOpen, setIsAddAgentModalOpen] = useState(false);
  const [editingAgent, setEditingAgent] = useState<
    import("../api/api.ts").AgentVO | null
  >(null);

  const [isAddKnowledgeBaseModalOpen, setIsAddKnowledgeBaseModalOpen] =
    useState(false);

  const { agents, createAgentHandle, deleteAgentHandle, updateAgentHandle } =
    useAgents();
  const { knowledgeBases, createKnowledgeBaseHandle } = useKnowledgeBases();

  const [activeKey, setActiveKey] = useState(() => {
    if (location.pathname.startsWith("/meeting-agent")) return "agent";
    if (location.pathname.startsWith("/agent")) return "agent";
    if (location.pathname.startsWith("/knowledge-base")) return "knowledgeBase";
    if (location.pathname.startsWith("/chat")) return "chat";
    return "agent";
  });

  const items: TabsProps["items"] = [
    {
      key: "agent",
      label: <span className="select-none">智能体助手</span>,
      children: (
        <AgentTabContent
          agents={agents}
          onSelectAgent={() => {}}
          onCreateAgentClick={() => {
            setIsAddAgentModalOpen(true);
            setEditingAgent(null);
          }}
          onEditAgent={(agent) => {
            setEditingAgent(agent);
            setIsAddAgentModalOpen(true);
          }}
          onDeleteAgent={deleteAgentHandle}
        />
      ),
    },
    {
      key: "chat",
      label: <span className="select-none">聊天记录</span>,
      children: <ChatTabContent />,
    },
    {
      key: "knowledgeBase",
      label: <span className="select-none">知识库</span>,
      children: (
        <KnowledgeBaseTabContent
          knowledgeBases={knowledgeBases}
          onCreateKnowledgeBaseClick={() => setIsAddKnowledgeBaseModalOpen(true)}
          onSelectKnowledgeBase={(knowledgeBaseId) => {
            navigate(`/knowledge-base/${knowledgeBaseId}`);
          }}
        />
      ),
    },
  ];

  return (
    <div className="px-4 flex flex-col h-full bg-white border-r border-slate-200">
      <div className="h-14 w-full flex items-center border-b border-slate-200">
        <div className="flex items-center gap-2.5 mx-2">
          <RobotOutlined className="text-xl text-indigo-600" />
          <div className="text-lg font-semibold select-none text-slate-900">JChatMind</div>
        </div>
      </div>

      <div className="pt-3">
        <Button
          type="primary"
          icon={<FileTextOutlined />}
          className="w-full"
          onClick={() => navigate("/meeting-agent")}
        >
          会议纪要agent
        </Button>
      </div>

      <div className="flex-1 min-h-0 flex flex-col pt-2">
        <Tabs activeKey={activeKey} onChange={setActiveKey} items={items} />
      </div>

      <AddAgentModal
        open={isAddAgentModalOpen}
        onClose={() => {
          setIsAddAgentModalOpen(false);
          setEditingAgent(null);
        }}
        createAgentHandle={createAgentHandle}
        updateAgentHandle={updateAgentHandle}
        editingAgent={editingAgent}
      />
      <AddKnowledgeBaseModal
        open={isAddKnowledgeBaseModalOpen}
        onClose={() => setIsAddKnowledgeBaseModalOpen(false)}
        createKnowledgeBaseHandle={createKnowledgeBaseHandle}
      />
    </div>
  );
};

export default SideMenu;
