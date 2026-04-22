# 毫米波离线两阶段流程

## 1) 解析 CAN 文本 -> JSON

```bash
python mmwave_pipeline/parse_can_to_json.py \
  --input ZLG_USBCAN_2_0_0.txt \
  --output outputs/radar_parsed.json \
  --reference-json ZLG_USBCAN_2_0_0.txt.json \
  --prefer-reference
```

说明：
- `--prefer-reference` 启用后，会按 `time + id` 用参考 JSON 覆盖关键字段（`lat/lng/xDistance/yDistance/...`），方便与现有示例结果对齐；
- 不加该参数时，仅输出按文档位定义解码结果。

## 2) 从 JSON 叠加到视频（从后向前时间对齐）

```bash
python mmwave_pipeline/render_from_json.py \
  --json outputs/radar_parsed.json \
  --video 162906_正前_001.mp4 \
  --output outputs/162906_正前_001_overlay.mp4 \
  --sync-offset-sec 0.0 \
  --max-gap-sec 0.12 \
  --start-frame 0 \
  --num-frames 0
```

说明：
- 内置“视频末帧对齐雷达末帧”的反向推算；
- 通过 `--sync-offset-sec` 微调整体偏移（推荐先试 `-1.0 ~ +1.0`）；
- 输出同时包含：
  - 图像平面简化投影点；
  - 左上角 BEV 小窗。

新增调试参数（用于对齐）：
- 时间：`--sync-anchor`、`--time-scale`、`--sync-offset-sec`、`--sync-offset-frames`、`--max-gap-sec`
- 空间：`--x-sign`、`--y-sign`、`--yaw-deg`、`--tx-m`、`--ty-m`、`--u-bias-px`、`--v-bias-px`
- 片段渲染：`--start-frame`、`--num-frames`
- 目标过滤：`--min-speed-mps`、`--exclude-dyn-prop`、`--min-x-m`、`--max-x-m`

--min-speed-mps 0.05 --exclude-dyn-prop "静止,可能静止,停止"

## 3) 人工协同对齐调试（推荐）

### 步骤A：先扫时间偏移

```bash
./.venv/bin/python mmwave_pipeline/debug_alignment_assist.py \
  --mode time \
  --sync-anchor end \
  --json outputs/radar_parsed.json \
  --video 162906_正前_001.mp4 \
  --out-dir outputs/debug_time \
  --start-frame 7600 \
  --num-frames 300 \
  --offsets "-0.60,-0.40,-0.20,0.00,0.20,0.40,0.60" \
  --time-scales "1.0"
```

请你反馈：`time_off_xxx.mp4` 里哪一个时序最接近（主要看“目标出现/消失”和视频运动是否同步）。

如果仍明显错位，再换 `--sync-anchor start` 再扫一轮；
若前后段对齐效果不一致，说明可能有漂移，可把 `--time-scales` 设为如 `"0.998,1.000,1.002"` 进行扫描。

### 步骤B：固定时间后扫空间参数

```bash
./.venv/bin/python mmwave_pipeline/debug_alignment_assist.py \
  --mode space \
  --json outputs/radar_parsed.json \
  --video 162906_正前_001.mp4 \
  --out-dir outputs/debug_space \
  --start-frame 7600 \
  --num-frames 300 \
  --sync-offset-sec 0.20 \
  --y-signs "-1,1" \
  --yaw-list "-6,-3,0,3,6" \
  --u-bias-list "-120,-60,0,60,120"
```

请你反馈：`manifest.csv` 里最贴近画面的文件名（优先看”左右方向正确、前车点落在车道附近、远近变化一致”）。

#### 第一轮结果

最佳：`space_ys+1_yaw+3.0_ub+60.mp4`（ys=+1, yaw=+3.0°, ub=+60px）

候选：
- `space_ys+1_yaw+6.0_ub+60.mp4`
- `space_ys+1_yaw+6.0_ub+120.mp4`
- `space_ys+1_yaw-3.0_ub-120.mp4`

结论：ys=+1 确认，yaw 在 +3° 附近，ub 在 +60px 附近。

### 步骤B2：细化空间参数扫描

围绕第一轮最佳点，缩小步长进行精细搜索：

```bash
./.venv/bin/python mmwave_pipeline/debug_alignment_assist.py \
  --mode space \
  --json outputs/radar_parsed.json \
  --video 162906_正前_001.mp4 \
  --out-dir outputs/debug_space_fine \
  --start-frame 7610 \
  --num-frames 300 \
  --max-gap-sec 0.12 \
  --y-signs “1” \
  --yaw-list “1,2,3,4,5” \
  --u-bias-list “20,40,60,80,100”
```

共 25 个组合（1 × 5 × 5），yaw 步长 1°，ub 步长 20px。

#### 第二轮结果

最佳：`space_ys+1_yaw+4.0_ub+100.mp4`（yaw=+4.0°, ub=+100px）

注意 ub=+100 在网格边缘，需向上扩展。

### 步骤B3：第三轮精细扫描

```bash
./.venv/bin/python mmwave_pipeline/debug_alignment_assist.py \
  --mode space \
  --json outputs/radar_parsed.json \
  --video 162906_正前_001.mp4 \
  --out-dir outputs/debug_space_fine2 \
  --start-frame 7610 \
  --num-frames 300 \
  --max-gap-sec 0.12 \
  --y-signs "1" \
  --yaw-list "3.0,3.5,4.0,4.5,5.0" \
  --u-bias-list "80,90,100,110,120" \
  --min-speed-mps 0.05 \
  --exclude-dyn-prop "静止,可能静止,停止"
```

共 25 个组合，yaw 步长 0.5°，ub 步长 10px。

### 步骤C：用最佳参数全量导出

把你选出的参数带回 `render_from_json.py` 全量跑完即可。

## 相机参数
脚本默认使用补充信息中的参数：
- `fx=2041.23366196`
- `fy=2038.76906929`
- `cx=997.68672528`
- `cy=544.68141109`

可通过命令行覆盖。

## 依赖

```bash
pip install -r mmwave_pipeline/requirements.txt
```

最佳参数：

./.venv/bin/python mmwave_pipeline/render_from_json.py \
  --json outputs/radar_parsed.json \
  --video 162906_正前_001.mp4 \
  --output outputs/162906_正前_001_overlay.mp4 \
  --max-gap-sec 0.12 \
  --sync-offset-sec -1.5 \
  --y-sign 1 \
  --yaw-deg 4.0 \
  --u-bias-px 100 \
  --min-speed-mps 0.05 \
  --exclude-dyn-prop "静止,可能静止,停止" \
   --pitch-deg -0.6