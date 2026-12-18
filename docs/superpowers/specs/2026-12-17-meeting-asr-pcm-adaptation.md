# 会管独立 ASR PCM 音频适配设计

## 目标

修复会管独立 ASR 在会议输入音频与配置采样率/声道不一致时于 `sendAudio()` 失败的问题。仅修改 `MEETING_MANAGEMENT` 独立 ASR 发送路径；阿里百炼 ASR、共享 mixer、服务方案选择及配置保持不变。

## 已确认现状

- 会管 ASR 的 AMR1 上传要求单声道 PCM S16LE，采样率必须与配置一致；帧为 20 ms，最多三帧组包。
- `IndependentStreamingTranscriptionService.sendAudio()` 当前直接验证输入格式，不做格式转换。
- `Participant` 把收到的音频格式和字节交给 streaming session；仓库测试使用 48 kHz、16-bit、双声道 `LINEAR` 输入。
- 仓库没有发现可复用的 PCM 重采样器，且不可改变共享媒体管线以免影响 Bailien。

## 设计

1. 新增会管专用 PCM 适配器，输入 `TranscriptionRequest` 音频字节及 `AudioFormat`，输出配置采样率的单声道 PCM S16LE。
2. 支持 `LINEAR` 16-bit PCM，支持 1 或 2 声道，支持明确 little-/big-endian（`NOT_SPECIFIED` 按当前 Jitsi 输入惯例解释为 little-endian）；立体声按声道平均下混。
3. 对采样率差异使用有状态线性插值重采样器，保留 callback 间的相位和边界样本；同速率单声道输入在语义上直通。转换不得在每个请求边界重置重采样时钟，且长会话缓存必须有界。
4. 转换结果交给现有 `Amr1FrameEncoder`；AMR1 帧率、封包规则和 WebSocket 生命周期不改变。
5. 未知/非 `LINEAR` 编码、非法采样率、位深不支持、声道数不支持、空或不完整 sample 数据应明确失败，记录安全的错误分类；不得记录音频或包含 token 的 endpoint。
6. 适配器只由 `IndependentStreamingTranscriptionService.Session` 使用，不改 `Participant`、`Transcriber`、Bailien 类或其配置。

## 验收

- 48 kHz 双声道 S16LE 输入可转换为 16 kHz 单声道 S16LE；输出样本数与时长对应，立体声下混数值正确。
- 分片边界不丢样、不重样；连续输入的输出与整段输入一致（允许线性插值舍入误差）。
- 长会话内只保留重采样所需的边界样本，不随会议时长无限增长。
- 16 kHz 单声道 S16LE 不发生采样率/声道变换。
- 大端输入正确解码；不支持格式和畸形数据被拒绝。
- 转换后的 PCM 可由 AMR1 encoder 按 16 kHz 生成合法头部和 payload。
- 会管 streaming session 使用适配结果；百炼实现及共享媒体数据流不变，既有回归测试通过。

## 范围外

- 修改生产服务器、ASR 服务配置或 Bailien 配置。
- 改变 AMR1 wire 协议、摘要/纪要路径或转录结果映射。
- 引入第三方音频依赖或调整共享 mixer 的输出格式。
