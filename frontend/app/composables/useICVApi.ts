/**
 * 统一 ICV API 接口封装
 * 集中管理 LiDAR 和 GNSS 所有请求
 * 直接使用后端返回的数据结构，不做额外映射
 */

interface CommonResponse<T> {
  code: number
  message: string
  data: T
}

interface PageResponse<T> {
  page: number
  size: number
  total: number
  items: T[]
}

// LiDAR 类型定义 - 直接对应后端 Response
interface LaserLidarImportResponse {
  scanId: number
  captureFile: string
  importedPackets: number
  importedPoints: number
  importedFrames: number
  observedDifopPackets: number
  motorRpm: number
  horizontalCorrectionA1Deg: number
  horizontalCorrectionA2Deg: number
  horizontalCorrectionA3Deg: number
  horizontalCorrectionA4Deg: number
  echoMode: string
}

interface LaserLidarScanResponse {
  id: number
  captureFile: string
  motorRpm: number
  echoMode: string
  horizontalCorrectionA1Deg: number
  horizontalCorrectionA2Deg: number
  horizontalCorrectionA3Deg: number
  horizontalCorrectionA4Deg: number
  importedPackets: number
  importedPoints: number
  importedFrames: number
  observedDifopPackets: number
  startedAt: string
  endedAt: string
  createdAt: string
}

interface LaserLidarFrameResponse {
  id: number
  scanId: number
  frameIndex: number
  packetIndex: number
  pointCount: number
  packetUtcTime: string
  pcapTimestamp: string
  azimuthStartDeg: number
  azimuthEndDeg: number
  createdAt: string
}

interface LaserLidarPointResponse {
  id: number
  scanId: number
  frameId: number
  packetIndex: number
  blockIndex: number
  channelIndex: number
  returnIndex: number
  echoMode: string
  deviceTimestampUs: number
  packetUtcTime: string
  firingTimeUtc: string
  realTimestampUs: number
  rawDistance: number
  distanceMeters: number
  intensity: number
  relativeAzimuthDeg: number
  horizontalCorrectionDeg: number
  correctedAzimuthDeg: number
  verticalAngleDeg: number
  xxMeters: number
  yyMeters: number
  zzMeters: number
}

// GNSS 类型定义 - 直接对应后端 Entity
interface GnssData {
  id: number
  timestamp: string
  header: string
  gpsWeek: number
  gpsTime: number
  heading: number
  pitch: number
  roll: number
  gyroX: number
  gyroY: number
  gyroZ: number
  accX: number
  accY: number
  accZ: number
  latitude: number
  longitude: number
  altitude: number
  ve: number
  vn: number
  vu: number
  v: number
  nsv1: number
  nsv2: number
  status: number
  age: number
  warning: number
  cs: string
  crlf: string
  rawData: string
  createdAt: string
}

interface GnssParseResult {
  filename: string
  totalLines: number
  successCount: number
  failedCount: number
  duplicateCount: number
  savedCount: number
  errors?: Array<{
    lineNumber: number
    lineContent: string
    errorMessage: string
  }>
}

interface MillimeterWaveLidarImportResponse {
  scanId: number
  fileName: string
  sensorId: number
  totalFrames: number
  objectsStored: number
  status: string
  totalObjectsInFile: number
  samplingRatio: number
  recommendedSamplingRatio: number
}

interface MillimeterWaveLidarScanResponse {
  id: number
  fileName: string
  sensorId: number
  totalFrames: number
  objectsStored: number
  status: string
  createdAt: string
}

interface MillimeterWaveLidarFrameResponse {
  id: number
  scanId: number
  timestamp: string
  measCounter: number
  nofObjects: number
  interfaceVersion: number
  objectId: number
  distLong: number
  distLat: number
  vrelLong: number
  vrelLat: number
  rcs: number
  dynProp: number
  distLongRms: number
  distLatRms: number
  vrelLongRms: number
  vrelLatRms: number
  arelLongRms: number
  arelLatRms: number
  orientationRms: number
  probOfExist: number
  measState: number
  arelLong: number
  arelLat: number
  orientationAngle: number
  objectLength: number
  objectWidth: number
  objectClass: number
  collisionWarning: number
  createdAt: string
}

interface ExportTaskCreateRequest {
  taskName: string
  dataType: 'gnss' | 'lidar' | 'mmwave'
  sourceTable?: string
  timeColumn?: string
  fields: string[]
  startTime: string
  endTime: string
  batchSize?: number
}

interface ExportTaskResponse {
  id: number
  userId: number
  taskName: string
  dataType: string
  status: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED'
  fields: string[]
  sourceTable: string
  timeColumn: string
  startTime: string
  endTime: string
  fileName?: string
  downloadUrl?: string
  errorMessage?: string
  createdAt: string
  updatedAt: string
  finishedAt?: string
}

interface VideoFrameRecord {
  id: number
  cameraId: string
  frameNumber: number
  timestamp: number
  datetime: string
  imageFormat: string
  width: number
  height: number
  imagePath: string
  imageSize: number
}

interface VideoProcessResponse {
  id: number
  video_file_id: number
  original_name: string
  status: string
  frame_count: number | null
  extracted_count: number | null
  fps: number | null
  duration_seconds: number | null
  compression_quality: number | null
  error_message: string | null
  created_at: string
  updated_at: string | null
  completed_at: string | null
}

interface VideoUploadParams {
  quality?: number
  frameInterval?: number
  targetWidth?: number
  targetHeight?: number
}

export const useICVApi = () => {
  const config = useRuntimeConfig()
  const baseURL = config.public.apiBase || 'http://localhost:8100'

  // 通用请求封装
  const request = async <T>(url: string, options: RequestInit = {}): Promise<T> => {
    const response = await fetch(`${baseURL}${url}`, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        ...options.headers,
      },
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    }

    const result: CommonResponse<T> = await response.json()

    if (result.code !== 200) {
      throw new Error(result.message || '请求失败')
    }

    return result.data
  }

  // ==================== LiDAR API ====================

  /**
   * 导入 PCAP 文件
   */
  const importLidarPcap = async (file: File, maxPackets?: number): Promise<LaserLidarImportResponse> => {
    const formData = new FormData()
    formData.append('pcapFile', file)
    if (maxPackets) {
      formData.append('maxPackets', String(maxPackets))
    }

    const response = await fetch(`${baseURL}/lidar/laser/import`, {
      method: 'POST',
      body: formData,
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    }

    const result: CommonResponse<LaserLidarImportResponse> = await response.json()

    if (result.code !== 200) {
      throw new Error(result.message || '导入失败')
    }

    return result.data
  }

  /**
   * 查询扫描记录详情
   */
  const getLidarScan = async (scanId: number): Promise<LaserLidarScanResponse> => {
    return request<LaserLidarScanResponse>(`/lidar/laser/scans/${scanId}`)
  }

  /**
   * 查询扫描记录列表（分页）
   */
  const listLidarScans = async (params: {
    captureFile?: string
    startTime?: string
    endTime?: string
    page?: number
    pageSize?: number
  }): Promise<PageResponse<LaserLidarScanResponse>> => {
    const query = new URLSearchParams()
    if (params.captureFile) query.append('captureFile', params.captureFile)
    if (params.startTime) query.append('startTime', params.startTime)
    if (params.endTime) query.append('endTime', params.endTime)
    query.append('page', String(params.page || 1))
    query.append('size', String(params.pageSize || 20))

    return request<PageResponse<LaserLidarScanResponse>>(`/lidar/laser/scans?${query}`)
  }

  /**
   * 查询帧列表（分页）
   */
  const listLidarFrames = async (params: {
    scanId: number
    frameIndexStart?: number
    frameIndexEnd?: number
    page?: number
    pageSize?: number
  }): Promise<PageResponse<LaserLidarFrameResponse>> => {
    const query = new URLSearchParams()
    query.append('scanId', String(params.scanId))
    if (params.frameIndexStart !== undefined) query.append('frameIndexStart', String(params.frameIndexStart))
    if (params.frameIndexEnd !== undefined) query.append('frameIndexEnd', String(params.frameIndexEnd))
    query.append('page', String(params.page || 1))
    query.append('size', String(params.pageSize || 20))

    return request<PageResponse<LaserLidarFrameResponse>>(`/lidar/laser/frames?${query}`)
  }

  /**
   * 查询点列表（分页）
   */
  const listLidarPoints = async (params: {
    scanId?: number
    frameId?: number
    channelIndex?: number
    startTime?: string
    endTime?: string
    page?: number
    pageSize?: number
  }): Promise<PageResponse<LaserLidarPointResponse>> => {
    const query = new URLSearchParams()
    if (params.scanId) query.append('scanId', String(params.scanId))
    if (params.frameId) query.append('frameId', String(params.frameId))
    if (params.channelIndex !== undefined) query.append('channelIndex', String(params.channelIndex))
    if (params.startTime) query.append('startTime', params.startTime)
    if (params.endTime) query.append('endTime', params.endTime)
    query.append('page', String(params.page || 1))
    query.append('size', String(params.pageSize || 100))

    return request<PageResponse<LaserLidarPointResponse>>(`/lidar/laser/points?${query}`)
  }

  // ==================== GNSS API ====================

  /**
   * 上传并解析 GNSS 数据文件
   */
  const uploadGnssFile = async (file: File): Promise<GnssParseResult> => {
    const formData = new FormData()
    formData.append('file', file)

    const response = await fetch(`${baseURL}/gnss/upload`, {
      method: 'POST',
      body: formData,
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    }

    const result: CommonResponse<GnssParseResult> = await response.json()

    if (result.code !== 200) {
      throw new Error(result.message || '上传失败')
    }

    return result.data
  }

  /**
   * 获取所有 GNSS 数据（注意：后端暂无分页）
   */
  const listAllGnssData = async (): Promise<GnssData[]> => {
    return request<GnssData[]>('/gnss/data')
  }

  /**
   * 根据 ID 获取 GNSS 数据
   */
  const getGnssDataById = async (id: number): Promise<GnssData> => {
    return request<GnssData>(`/gnss/data/${id}`)
  }

  /**
   * 根据时间范围查询 GNSS 数据
   */
  const listGnssDataByTimeRange = async (startTime: string, endTime: string): Promise<GnssData[]> => {
    const query = new URLSearchParams()
    query.append('startTime', startTime)
    query.append('endTime', endTime)
    return request<GnssData[]>(`/gnss/data/range?${query}`)
  }

  /**
   * 删除所有 GNSS 数据
   */
  const deleteAllGnssData = async (): Promise<{ deletedCount: number }> => {
    return request<{ deletedCount: number }>('/gnss/data', {
      method: 'DELETE',
    })
  }

  /**
   * 获取 GNSS 列表（前端分页模拟）
   * @deprecated 建议直接使用 listAllGnssData 并在前端处理分页
   */
  const getGnssList = async (params: { page: number; pageSize: number }) => {
    const allData = await listAllGnssData()
    const start = (params.page - 1) * params.pageSize
    const end = start + params.pageSize

    return {
      records: allData.slice(start, end),
      total: allData.length,
    }
  }

  /**
   * 清空 GNSS 数据（别名）
   */
  const clearGnssData = deleteAllGnssData

  // ==================== Millimeter Wave LiDAR API ====================

  /**
   * 上传并导入毫米波雷达数据文件
   */
  const importMillimeterWaveFile = async (file: File, sensorId = 0, samplingRatio = 1): Promise<MillimeterWaveLidarImportResponse> => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('sensorId', String(sensorId))
    formData.append('samplingRatio', String(samplingRatio))

    const response = await fetch(`${baseURL}/lidar/mw/import`, {
      method: 'POST',
      body: formData,
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    }

    const result: CommonResponse<MillimeterWaveLidarImportResponse> = await response.json()

    if (result.code !== 200) {
      throw new Error(result.message || '导入失败')
    }

    return result.data
  }

  /**
   * 查询毫米波扫描记录（分页）
   */
  const listMillimeterWaveScans = async (params: {
    fileName?: string
    startTime?: string
    endTime?: string
    page?: number
    pageSize?: number
  }): Promise<PageResponse<MillimeterWaveLidarScanResponse>> => {
    const query = new URLSearchParams()
    if (params.fileName) query.append('fileName', params.fileName)
    if (params.startTime) query.append('startTime', params.startTime)
    if (params.endTime) query.append('endTime', params.endTime)
    query.append('page', String(params.page || 1))
    query.append('size', String(params.pageSize || 20))

    return request<PageResponse<MillimeterWaveLidarScanResponse>>(`/lidar/mw/scans?${query}`)
  }

  /**
   * 查询毫米波帧（目标对象）列表（分页）
   */
  const listMillimeterWaveFrames = async (params: {
    scanId: number
    measCounterStart?: number
    measCounterEnd?: number
    page?: number
    pageSize?: number
  }): Promise<PageResponse<MillimeterWaveLidarFrameResponse>> => {
    const query = new URLSearchParams()
    query.append('scanId', String(params.scanId))
    if (params.measCounterStart !== undefined) query.append('measCounterStart', String(params.measCounterStart))
    if (params.measCounterEnd !== undefined) query.append('measCounterEnd', String(params.measCounterEnd))
    query.append('page', String(params.page || 1))
    query.append('size', String(params.pageSize || 20))

    return request<PageResponse<MillimeterWaveLidarFrameResponse>>(`/lidar/mw/frames?${query}`)
  }

  // ==================== Export Task API ====================

  /**
   * 创建数据导出任务
   */
  const createExportTask = async (payload: ExportTaskCreateRequest): Promise<ExportTaskResponse> => {
    return request<ExportTaskResponse>('/exports/tasks', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  }

  /**
   * 查询导出任务详情
   */
  const getExportTask = async (taskId: number): Promise<ExportTaskResponse> => {
    return request<ExportTaskResponse>(`/exports/tasks/${taskId}`)
  }

  /**
   * 下载导出任务文件
   */
  const downloadExportTask = async (taskId: number): Promise<Blob> => {
    const response = await fetch(`${baseURL}/exports/tasks/${taskId}/download`)
    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    }
    return response.blob()
  }

  // ==================== Video Frame API ====================

  /**
   * 获取所有摄像头 ID 列表
   */
  const listCameraIds = async (): Promise<string[]> => {
    const response = await fetch(`${baseURL}/video/frames/cameras`)
    if (!response.ok) throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    return response.json()
  }

  /**
   * 统计指定摄像头帧数量
   */
  const countVideoFrames = async (
    cameraId: string,
    startTime?: string,
    endTime?: string,
  ): Promise<{ cameraId: string; count: number }> => {
    const query = new URLSearchParams()
    if (startTime) query.append('startTime', startTime)
    if (endTime) query.append('endTime', endTime)
    const qs = query.toString()
    const response = await fetch(`${baseURL}/video/frames/${cameraId}/count${qs ? `?${qs}` : ''}`)
    if (!response.ok) throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    return response.json()
  }

  // ==================== Video Process API (Python backend) ====================

  const pyApiBase = config.public.pyApiBase || '/py-api'

  const uploadVideoForProcessing = async (file: File, params: VideoUploadParams = {}): Promise<VideoProcessResponse> => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('file_mtime_ms', String(file.lastModified))
    if (params.quality !== undefined) formData.append('quality', String(params.quality))
    if (params.frameInterval !== undefined) formData.append('frame_interval', String(params.frameInterval))
    if (params.targetWidth !== undefined) formData.append('target_width', String(params.targetWidth))
    if (params.targetHeight !== undefined) formData.append('target_height', String(params.targetHeight))

    const response = await fetch(`${pyApiBase}/video/process`, {
      method: 'POST',
      body: formData,
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    }

    const result: CommonResponse<VideoProcessResponse> = await response.json()
    if (result.code !== 200) {
      throw new Error(result.message || '视频上传失败')
    }
    return result.data
  }

  const listVideoProcesses = async (status?: string): Promise<VideoProcessResponse[]> => {
    const query = status ? `?status=${status}` : ''
    const response = await fetch(`${pyApiBase}/video/processes${query}`)
    if (!response.ok) throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    const result: CommonResponse<VideoProcessResponse[]> = await response.json()
    if (result.code !== 200) throw new Error(result.message || '查询失败')
    return result.data
  }

  const getVideoProcess = async (processId: number): Promise<VideoProcessResponse> => {
    const response = await fetch(`${pyApiBase}/video/processes/${processId}`)
    if (!response.ok) throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    const result: CommonResponse<VideoProcessResponse> = await response.json()
    if (result.code !== 200) throw new Error(result.message || '查询失败')
    return result.data
  }

  const cancelVideoProcess = async (processId: number): Promise<VideoProcessResponse> => {
    const response = await fetch(`${pyApiBase}/video/processes/${processId}/cancel`, { method: 'POST' })
    if (!response.ok) throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    const result: CommonResponse<VideoProcessResponse> = await response.json()
    if (result.code !== 200) throw new Error(result.message || '取消失败')
    return result.data
  }

  return {
    // LiDAR
    importLidarPcap,
    getLidarScan,
    listLidarScans,
    listLidarFrames,
    listLidarPoints,

    // GNSS
    uploadGnssFile,
    listAllGnssData,
    getGnssDataById,
    listGnssDataByTimeRange,
    deleteAllGnssData,
    getGnssList,
    clearGnssData,

    // Millimeter Wave
    importMillimeterWaveFile,
    listMillimeterWaveScans,
    listMillimeterWaveFrames,

    // Export
    createExportTask,
    getExportTask,
    downloadExportTask,

    // Video Frames
    listCameraIds,
    countVideoFrames,

    // Video Process (Python)
    uploadVideoForProcessing,
    listVideoProcesses,
    getVideoProcess,
    cancelVideoProcess,
  }
}

// 导出类型供组件使用
export type {
  LaserLidarImportResponse,
  LaserLidarScanResponse,
  LaserLidarFrameResponse,
  LaserLidarPointResponse,
  GnssData,
  GnssParseResult,
  MillimeterWaveLidarImportResponse,
  MillimeterWaveLidarScanResponse,
  MillimeterWaveLidarFrameResponse,
  ExportTaskCreateRequest,
  ExportTaskResponse,
  VideoFrameRecord,
  VideoProcessResponse,
  VideoUploadParams,
  PageResponse,
}
