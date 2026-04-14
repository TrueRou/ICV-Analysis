/**
 * 统一 ICV API 接口封装
 * 集中管理 LiDAR 和 GNSS 所有请求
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

interface RawPageResponse<T> {
  page: number
  size: number
  total: number | string
  items: T[]
}

// LiDAR 类型定义
interface LaserLidarImportResponse {
  scanId: number
  captureFile: string
  totalPackets: number
  totalFrames: number
  totalPoints: number
  importTime: string
}

interface LaserLidarScanResponse {
  scanId: number
  captureFile: string
  totalPackets: number
  totalFrames: number
  totalPoints: number
  startTime: string
  endTime: string
  importTime: string
}

interface LaserLidarFrameResponse {
  frameId: number
  scanId: number
  frameIndex: number
  timestamp: string
  totalPoints: number
}

interface LaserLidarPointResponse {
  pointId: number
  frameId: number
  scanId: number
  channelIndex: number
  distance: string
  reflectivity: number
  azimuth: number
  elevation: number
  timestamp: string
  x: string
  y: string
  z: string
}

// GNSS 类型定义
interface GnssData {
  id: number
  gpsWeek: number
  gpsTime: number
  heading: number
  pitch: number
  roll: number
  latitude: number
  longitude: number
  altitude: number
  velocityEast: number
  velocityNorth: number
  velocityUp: number
  baselineLength: number
  nsvNum: number
  status: string
  createTime: string
}

interface RawLaserLidarImportResponse {
  scanId: number
  captureFile: string
  importedPackets?: number
  importedFrames?: number
  importedPoints?: number
}

interface RawLaserLidarScanResponse {
  id: number
  captureFile: string
  importedPackets?: number
  importedFrames?: number
  importedPoints?: number
  startedAt?: string
  endedAt?: string
  createdAt?: string
}

interface RawLaserLidarFrameResponse {
  id: number
  scanId: number
  frameIndex: number
  pointCount?: number
  packetUtcTime?: string
  pcapTimestamp?: string
}

interface RawLaserLidarPointResponse {
  id: number
  frameId: number
  scanId: number
  channelIndex: number
  distanceMeters?: number
  intensity?: number
  correctedAzimuthDeg?: number
  verticalAngleDeg?: number
  firingTimeUtc?: string
  packetUtcTime?: string
  xmeters?: number
  ymeters?: number
  zmeters?: number
  deviceTimestampUs?: string
}

interface RawGnssData {
  id: number
  gpsWeek?: number
  gpsTime?: number
  heading?: number
  pitch?: number
  roll?: number
  latitude?: number
  longitude?: number
  altitude?: number
  ve?: number
  vn?: number
  vu?: number
  v?: number
  nsv1?: number
  nsv2?: number
  status?: number | string
  createdAt?: string
  timestamp?: string
}

interface GnssParseResult {
  filename: string
  totalLines: number
  successCount: number
  failedCount: number
  duplicateCount: number
  savedCount: number
}

export const useICVApi = () => {
  const config = useRuntimeConfig()
  const baseURL = config.public.apiBase || 'http://localhost:8100'

  const toIsoDateTime = (value?: string) => {
    if (!value)
      return undefined
    return value.includes('T') ? value : value.replace(' ', 'T')
  }

  const mapLidarImport = (raw: RawLaserLidarImportResponse): LaserLidarImportResponse => {
    return {
      scanId: raw.scanId,
      captureFile: raw.captureFile,
      totalPackets: raw.importedPackets || 0,
      totalFrames: raw.importedFrames || 0,
      totalPoints: raw.importedPoints || 0,
      importTime: '',
    }
  }

  const mapLidarScan = (raw: RawLaserLidarScanResponse): LaserLidarScanResponse => {
    return {
      scanId: raw.id,
      captureFile: raw.captureFile,
      totalPackets: raw.importedPackets || 0,
      totalFrames: raw.importedFrames || 0,
      totalPoints: raw.importedPoints || 0,
      startTime: raw.startedAt || '',
      endTime: raw.endedAt || '',
      importTime: raw.createdAt || '',
    }
  }

  const mapLidarFrame = (raw: RawLaserLidarFrameResponse): LaserLidarFrameResponse => {
    return {
      frameId: raw.id,
      scanId: raw.scanId,
      frameIndex: raw.frameIndex,
      timestamp: raw.packetUtcTime || raw.pcapTimestamp || '',
      totalPoints: raw.pointCount || 0,
    }
  }

  const mapLidarPoint = (raw: RawLaserLidarPointResponse): LaserLidarPointResponse => {
    return {
      pointId: raw.id,
      frameId: raw.frameId,
      scanId: raw.scanId,
      channelIndex: raw.channelIndex,
      distance: raw.distanceMeters?.toFixed(2) || '0',
      reflectivity: raw.intensity || 0,
      azimuth: raw.correctedAzimuthDeg || 0,
      elevation: raw.verticalAngleDeg || 0,
      timestamp: raw.firingTimeUtc || raw.packetUtcTime || raw.deviceTimestampUs || '',
      x: raw.xmeters?.toFixed(2) || '0',
      y: raw.ymeters?.toFixed(2) || '0',
      z: raw.zmeters?.toFixed(2) || '0',
    }
  }

  const mapGnss = (raw: RawGnssData): GnssData => {
    return {
      id: raw.id,
      gpsWeek: raw.gpsWeek || 0,
      gpsTime: raw.gpsTime || 0,
      heading: raw.heading || 0,
      pitch: raw.pitch || 0,
      roll: raw.roll || 0,
      latitude: raw.latitude || 0,
      longitude: raw.longitude || 0,
      altitude: raw.altitude || 0,
      velocityEast: raw.ve || 0,
      velocityNorth: raw.vn || 0,
      velocityUp: raw.vu || 0,
      baselineLength: raw.v || 0,
      nsvNum: raw.nsv1 || raw.nsv2 || 0,
      status: String(raw.status ?? ''),
      createTime: raw.createdAt || raw.timestamp || '',
    }
  }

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

    const result: CommonResponse<RawLaserLidarImportResponse> = await response.json()

    if (result.code !== 200) {
      throw new Error(result.message || '导入失败')
    }

    return mapLidarImport(result.data)
  }

  /**
   * 查询扫描记录详情
   */
  const getLidarScan = async (scanId: number): Promise<LaserLidarScanResponse> => {
    const raw = await request<RawLaserLidarScanResponse>(`/lidar/laser/scans/${scanId}`)
    return mapLidarScan(raw)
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
    const start = toIsoDateTime(params.startTime)
    const end = toIsoDateTime(params.endTime)
    if (start) query.append('startTime', start)
    if (end) query.append('endTime', end)
    query.append('page', String(params.page || 1))
    query.append('size', String(params.pageSize || 20))

    const raw = await request<RawPageResponse<RawLaserLidarScanResponse>>(`/lidar/laser/scans?${query}`)
    return {
      page: raw.page,
      size: raw.size,
      total: Number(raw.total || 0),
      items: (raw.items || []).map(mapLidarScan),
    }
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

    const raw = await request<RawPageResponse<RawLaserLidarFrameResponse>>(`/lidar/laser/frames?${query}`)
    return {
      page: raw.page,
      size: raw.size,
      total: Number(raw.total || 0),
      items: (raw.items || []).map(mapLidarFrame),
    }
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
    const start = toIsoDateTime(params.startTime)
    const end = toIsoDateTime(params.endTime)
    if (start) query.append('startTime', start)
    if (end) query.append('endTime', end)
    query.append('page', String(params.page || 1))
    query.append('size', String(params.pageSize || 100))

    const raw = await request<RawPageResponse<RawLaserLidarPointResponse>>(`/lidar/laser/points?${query}`)
    console.log(raw)
    return {
      page: raw.page,
      size: raw.size,
      total: Number(raw.total || 0),
      items: (raw.items || []).map(mapLidarPoint),
    }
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
    const raw = await request<RawGnssData[]>('/gnss/data')
    return (raw || []).map(mapGnss)
  }

  /**
   * 根据 ID 获取 GNSS 数据
   */
  const getGnssDataById = async (id: number): Promise<GnssData> => {
    const raw = await request<RawGnssData>(`/gnss/data/${id}`)
    return mapGnss(raw)
  }

  /**
   * 根据时间范围查询 GNSS 数据
   */
  const listGnssDataByTimeRange = async (startTime: string, endTime: string): Promise<GnssData[]> => {
    const query = new URLSearchParams()
    query.append('startTime', startTime)
    query.append('endTime', endTime)
    const raw = await request<RawGnssData[]>(`/gnss/data/range?${query}`)
    return (raw || []).map(mapGnss)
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
   */
  const getGnssList = async (params: { page: number; pageSize: number }) => {
    const allData = await listAllGnssData()
    const start = (params.page - 1) * params.pageSize
    const end = start + params.pageSize

    return {
      records: allData.slice(start, end).map(item => ({
        id: item.id,
        time: item.createTime,
        lat: item.latitude,
        lng: item.longitude,
        alt: item.altitude,
      })),
      total: allData.length,
    }
  }

  /**
   * 清空 GNSS 数据（别名）
   */
  const clearGnssData = deleteAllGnssData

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
  PageResponse,
}
