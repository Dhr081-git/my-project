import { useEffect, useMemo, useState } from "react";
import {
  Alert,
  Button,
  Card,
  Divider,
  Form,
  Input,
  List,
  message,
  Popconfirm,
  Space,
  Spin,
  Tag,
  Typography,
  Upload,
} from "antd";
import { DeleteOutlined, UploadOutlined } from "@ant-design/icons";
import {
  deleteMeetingTask,
  getMeetingTaskDetail,
  getMeetingTaskHistory,
  sendMeetingSummaryEmail,
  triggerMeetingSummary,
  updateMeetingSummary,
  uploadMeetingAudio,
  type MeetingTaskDetailResponse,
  type MeetingTaskHistoryItem,
} from "../../api/api";

const { Title, Text } = Typography;

const statusColorMap: Record<string, string> = {
  UPLOADED: "default",
  TRANSCRIBING: "processing",
  TRANSCRIBED: "processing",
  GENERATING_SUMMARY: "processing",
  PENDING_EDIT: "warning",
  PENDING_SEND: "gold",
  SENT: "success",
  FAILED: "error",
};

const statusTextMap: Record<string, string> = {
  UPLOADED: "已上传",
  TRANSCRIBING: "转写中",
  TRANSCRIBED: "已转写",
  GENERATING_SUMMARY: "生成纪要中",
  PENDING_EDIT: "待编辑",
  PENDING_SEND: "待发送",
  SENT: "已发送",
  FAILED: "失败",
};

const emailStatusTextMap: Record<string, string> = {
  PENDING: "发送中",
  SUCCESS: "成功",
  FAILED: "失败",
};

const getStatusText = (status?: string) => (status ? statusTextMap[status] || status : "未知");
const getEmailStatusText = (status?: string) => (status ? emailStatusTextMap[status] || status : "未知");

export default function MeetingAgentView() {
  const [history, setHistory] = useState<MeetingTaskHistoryItem[]>([]);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [selectedTaskId, setSelectedTaskId] = useState<string>();
  const [detail, setDetail] = useState<MeetingTaskDetailResponse>();
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [processing, setProcessing] = useState(false);
  const [savingSummary, setSavingSummary] = useState(false);
  const [sendingEmail, setSendingEmail] = useState(false);
  const [deletingTaskId, setDeletingTaskId] = useState<string>();

  const [summaryTitle, setSummaryTitle] = useState("");
  const [summaryContent, setSummaryContent] = useState("");
  const [emailTo, setEmailTo] = useState("");
  const [emailCc, setEmailCc] = useState("");
  const [emailSubject, setEmailSubject] = useState("会议纪要");

  const canSaveSummary = useMemo(() => {
    if (!detail) return false;
    return ["PENDING_EDIT", "PENDING_SEND", "FAILED"].includes(detail.status);
  }, [detail]);

  const loadHistory = async () => {
    setLoadingHistory(true);
    try {
      const res = await getMeetingTaskHistory({ page: 1, size: 50 });
      const records = res.records || [];
      setHistory(records);

      if (!records.length) {
        setSelectedTaskId(undefined);
        setDetail(undefined);
        return;
      }

      const exists = selectedTaskId && records.some((item) => item.taskId === selectedTaskId);
      if (!exists) {
        setSelectedTaskId(records[0].taskId);
      }
    } catch (error) {
      message.error(error instanceof Error ? error.message : "加载历史失败");
    } finally {
      setLoadingHistory(false);
    }
  };

  const loadDetail = async (taskId: string) => {
    setLoadingDetail(true);
    try {
      const res = await getMeetingTaskDetail(taskId);
      setDetail(res);
      setSummaryTitle(res.title || "");
      setSummaryContent(res.editedSummary || res.generatedSummary || "");
      setEmailSubject(`会议纪要｜${res.title || "未命名会议"}`);
    } catch (error) {
      message.error(error instanceof Error ? error.message : "加载详情失败");
    } finally {
      setLoadingDetail(false);
    }
  };

  useEffect(() => {
    loadHistory();
  }, []);

  useEffect(() => {
    if (selectedTaskId) {
      loadDetail(selectedTaskId);
    }
  }, [selectedTaskId]);

  const onUploadFile = async (file: File) => {
    setUploading(true);
    try {
      await uploadMeetingAudio(file.name.replace(/\.[^.]+$/, ""), file);
      message.success("上传成功");
      await loadHistory();
    } catch (error) {
      message.error(error instanceof Error ? error.message : "上传失败");
    } finally {
      setUploading(false);
    }
    return false;
  };

  const handleGenerate = async () => {
    if (!selectedTaskId) return;
    setProcessing(true);
    try {
      await triggerMeetingSummary(selectedTaskId);
      message.success("已完成转写和纪要生成");
      await loadDetail(selectedTaskId);
      await loadHistory();
    } catch (error) {
      message.error(error instanceof Error ? error.message : "生成失败");
    } finally {
      setProcessing(false);
    }
  };

  const handleSaveSummary = async () => {
    if (!selectedTaskId) return;
    setSavingSummary(true);
    try {
      await updateMeetingSummary(selectedTaskId, {
        title: summaryTitle,
        content: summaryContent,
      });
      message.success("纪要已保存");
      await loadDetail(selectedTaskId);
      await loadHistory();
    } catch (error) {
      message.error(error instanceof Error ? error.message : "保存失败");
    } finally {
      setSavingSummary(false);
    }
  };

  const handleDeleteTask = async (taskId: string) => {
    setDeletingTaskId(taskId);
    try {
      await deleteMeetingTask(taskId);
      message.success("任务已删除");
      if (selectedTaskId === taskId) {
        setSelectedTaskId(undefined);
        setDetail(undefined);
      }
      await loadHistory();
    } catch (error) {
      message.error(error instanceof Error ? error.message : "删除失败");
    } finally {
      setDeletingTaskId(undefined);
    }
  };

  const handleSendEmail = async () => {
    if (!selectedTaskId) return;
    const recipients = emailTo
      .split(/[;,\s]+/)
      .map((item) => item.trim())
      .filter(Boolean);
    const cc = emailCc
      .split(/[;,\s]+/)
      .map((item) => item.trim())
      .filter(Boolean);

    if (!recipients.length) {
      message.warning("请填写至少一个收件人邮箱");
      return;
    }

    setSendingEmail(true);
    try {
      await sendMeetingSummaryEmail(selectedTaskId, {
        recipients,
        cc: cc.length ? cc : undefined,
        subject: emailSubject,
        content: summaryContent,
      });
      message.success("发送请求完成");
      await loadDetail(selectedTaskId);
      await loadHistory();
    } catch (error) {
      message.error(error instanceof Error ? error.message : "邮件发送失败");
    } finally {
      setSendingEmail(false);
    }
  };

  return (
    <div className="h-full bg-slate-100 p-4">
      <div className="grid h-full grid-cols-12 gap-4">
        <Card className="col-span-4 h-full overflow-hidden">
          <Space direction="vertical" className="w-full" size={12}>
            <Title level={4} className="!mb-0">
              会议纪要 Agent
            </Title>
            <Upload beforeUpload={onUploadFile} showUploadList={false}>
              <Button icon={<UploadOutlined />} loading={uploading} block>
                上传会议音频
              </Button>
            </Upload>
            <Button
              type="primary"
              onClick={handleGenerate}
              disabled={!selectedTaskId}
              loading={processing}
              block
            >
              生成会议纪要
            </Button>
            <Divider className="!my-2" />
            <Spin spinning={loadingHistory}>
              <List
                size="small"
                className="max-h-[65vh] overflow-auto"
                dataSource={history}
                locale={{ emptyText: "暂无会议任务" }}
                renderItem={(item) => (
                  <List.Item className="rounded px-2 hover:bg-slate-50">
                    <div className="w-full">
                      <div className="flex items-center justify-between gap-2">
                        <Text
                          strong
                          className="cursor-pointer"
                          onClick={() => setSelectedTaskId(item.taskId)}
                        >
                          {item.title}
                        </Text>
                        <Space size={6}>
                          <Tag color={statusColorMap[item.status] || "default"}>{getStatusText(item.status)}</Tag>
                          <Popconfirm
                            title="确认删除这个会议任务？"
                            description="会同时删除关联纪要与邮件记录。"
                            okText="删除"
                            cancelText="取消"
                            onConfirm={() => handleDeleteTask(item.taskId)}
                          >
                            <Button
                              danger
                              type="text"
                              size="small"
                              icon={<DeleteOutlined />}
                              loading={deletingTaskId === item.taskId}
                            />
                          </Popconfirm>
                        </Space>
                      </div>
                      <Text type="secondary" className="text-xs">
                        {item.updatedAt}
                      </Text>
                    </div>
                  </List.Item>
                )}
              />
            </Spin>
          </Space>
        </Card>

        <Card className="col-span-8 h-full overflow-auto">
          {!selectedTaskId ? (
            <Alert type="info" message="请选择左侧任务开始处理" showIcon />
          ) : (
            <Spin spinning={loadingDetail}>
              <Space direction="vertical" className="w-full" size={16}>
                <div className="flex items-center justify-between">
                  <Title level={4} className="!mb-0">
                    任务详情
                  </Title>
                  <Tag color={statusColorMap[detail?.status || ""] || "default"}>
                    {getStatusText(detail?.status)}
                  </Tag>
                </div>

                {detail?.failReason ? (
                  <Alert type="error" showIcon message={`失败原因：${detail.failReason}`} />
                ) : null}

                <Form layout="vertical">
                  <Form.Item label="纪要标题">
                    <Input
                      value={summaryTitle}
                      onChange={(e) => setSummaryTitle(e.target.value)}
                      disabled={!canSaveSummary}
                    />
                  </Form.Item>
                  <Form.Item label="纪要内容">
                    <Input.TextArea
                      value={summaryContent}
                      onChange={(e) => setSummaryContent(e.target.value)}
                      rows={14}
                      disabled={!canSaveSummary}
                    />
                  </Form.Item>
                  <Space>
                    <Button
                      type="primary"
                      onClick={handleSaveSummary}
                      loading={savingSummary}
                      disabled={!canSaveSummary}
                    >
                      保存纪要
                    </Button>
                  </Space>
                </Form>

                <Divider />

                <Form layout="vertical">
                  <Form.Item label="收件人（多个用逗号或空格分隔）">
                    <Input value={emailTo} onChange={(e) => setEmailTo(e.target.value)} />
                  </Form.Item>
                  <Form.Item label="抄送">
                    <Input value={emailCc} onChange={(e) => setEmailCc(e.target.value)} />
                  </Form.Item>
                  <Form.Item label="邮件标题">
                    <Input value={emailSubject} onChange={(e) => setEmailSubject(e.target.value)} />
                  </Form.Item>
                  <Button type="primary" onClick={handleSendEmail} loading={sendingEmail}>
                    发送会议纪要邮件
                  </Button>
                </Form>

                <Divider />
                <Title level={5} className="!mb-0">
                  邮件发送记录
                </Title>
                <List
                  size="small"
                  bordered
                  dataSource={detail?.emailRecords || []}
                  locale={{ emptyText: "暂无邮件记录" }}
                  renderItem={(record) => (
                    <List.Item>
                      <div className="w-full">
                        <div className="flex items-center justify-between">
                          <Text>{record.subject}</Text>
                          <Tag
                            color={
                              record.sendStatus === "SUCCESS"
                                ? "success"
                                : record.sendStatus === "PENDING"
                                  ? "processing"
                                  : "error"
                            }
                          >
                            {getEmailStatusText(record.sendStatus)}
                          </Tag>
                        </div>
                        <Text type="secondary" className="text-xs">
                          {record.createdAt}
                        </Text>
                      </div>
                    </List.Item>
                  )}
                />
              </Space>
            </Spin>
          )}
        </Card>
      </div>
    </div>
  );
}
