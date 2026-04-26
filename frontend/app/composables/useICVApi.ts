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

interface AuthStorageData {
    accessToken: string
    refreshToken: string
    expiresAt: number
}

interface UserAuthTokenRawResponse {
    access_token: string
    refresh_token: string
    token_type: string
    expires_in: number
}

interface UserAuthTokenResponse {
    accessToken: string
    refreshToken: string
    tokenType: string
    expiresIn: number
}

interface UserRegisterRequest {
    username: string
    password: string
    email: string
}

interface UserResponse {
    id: number
    username: string
    email: string
}

interface RoleResponse {
    id: number
    code: string
    name: string
    description?: string
}

interface UserAccessResponse {
    userId: number
    username: string
    roles: RoleResponse[]
    permissions: string[]
}

interface PermissionResponse {
    id: number
    code: string
    name: string
    description?: string
}

interface PageResponse<T> {
    page: number
    size: number
    total: number
    items: T[]
}

interface AuditLogResponse {
    id: number
    userId: number
    username?: string
    action: string
    targetType: string
    targetId: number
    targetDesc?: string
    details?: string
    ipAddress?: string
    createdAt: string
}

interface LoginLogResponse {
    id: number
    userId: number
    username: string
    loginStatus: string
    failureReason?: string
    ipAddress?: string
    createdAt: string
}

// LiDAR 类型定义 - 直接对应后端 Response
interface LaserLidarImportResponse {
    scanId: number
    captureFile: string
    importedFrames: number
    importedPoints: number
    downsampleRatio: number
}

interface LaserLidarScanResponse {
    id: number
    captureFile: string
    importedFrames: number
    importedPoints: number
    downsampleRatio: number
    createdAt: string
}

interface LaserLidarFrameResponse {
    id: number
    scanId: number
    frameIndex: number
    pointCount: number
    timestampStart: number
    timestampEnd: number
}

interface LaserLidarPointResponse {
    id: number
    scanId: number
    frameId: number
    timestamp: number
    x: number
    y: number
    z: number
    intensity: number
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
    timestamp: string | number[]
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
    createdAt: string | number[]
}

type ExportDataset
    = | 'gnss.data'
        | 'lidar.scan'
        | 'lidar.frame'
        | 'lidar.point'
        | 'mmwave.scan'
        | 'mmwave.object'

type ExportMode = 'summary' | 'detail'

interface ExportTaskCreateRequest {
    taskName: string
    dataType: 'gnss' | 'lidar' | 'mmwave'
    dataset?: ExportDataset
    mode?: ExportMode
    sourceTable?: string
    timeColumn?: string
    filters?: Record<string, unknown>
    fields: string[]
    startTime?: string
    endTime?: string
    batchSize?: number
}

interface ExportTaskResponse {
    id: number
    userId: number
    taskName: string
    dataType: string
    dataset?: ExportDataset
    mode?: ExportMode
    status: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED'
    fields: string[]
    filters?: Record<string, unknown>
    sourceTable: string
    timeColumn: string
    startTime?: string
    endTime?: string
    fileName?: string
    downloadUrl?: string
    errorMessage?: string
    createdAt: string
    updatedAt: string
    finishedAt?: string
}

interface VideoProcessPublic {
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

interface VideoProcessCreateRequest {
    file: File
    fileMtime?: number
    quality?: number
    frameInterval?: number
}

type VideoProcessResponse = VideoProcessPublic
type VideoUploadParams = Omit<VideoProcessCreateRequest, 'file' | 'fileMtime'>

/** 时间段回放 — 2分钟切片 */
interface VideoTimeSlot {
    startTime: string
    endTime: string
    label: string
    frameCount: number
    cameraId: string
}

export function useICVApi() {
    const baseURL = '/api'
    const authStorageKey = 'icv.auth'

    const accessToken = useState<string | null>('auth.accessToken', () => null)
    const refreshTokenState = useState<string | null>('auth.refreshToken', () => null)
    const expiresAt = useState<number>('auth.expiresAt', () => 0)

    const getAuthorizationHeader = (): Record<string, string> => {
        if (!accessToken.value)
            return {}
        return {
            Authorization: `Bearer ${accessToken.value}`,
        }
    }

    const setTokenData = (payload: UserAuthTokenResponse) => {
        accessToken.value = payload.accessToken
        refreshTokenState.value = payload.refreshToken
        expiresAt.value = Date.now() + payload.expiresIn * 1000

        if (import.meta.client) {
            const authStoragePayload: AuthStorageData = {
                accessToken: payload.accessToken,
                refreshToken: payload.refreshToken,
                expiresAt: expiresAt.value,
            }
            localStorage.setItem(authStorageKey, JSON.stringify(authStoragePayload))
        }
    }

    const clearTokenData = () => {
        accessToken.value = null
        refreshTokenState.value = null
        expiresAt.value = 0
        if (import.meta.client) {
            localStorage.removeItem(authStorageKey)
        }
    }

    const mapErrorMessage = (status: number, backendMessage?: string, fallback = '请求失败') => {
        if (backendMessage)
            return backendMessage

        if (status === 401)
            return '用户名或密码错误'
        if (status === 403)
            return '当前账号没有权限执行该操作'
        if (status >= 500)
            return '服务器繁忙，请稍后重试'
        return fallback
    }

    const extractErrorMessage = async (response: Response) => {
        const contentType = response.headers.get('content-type') || ''
        if (!contentType.includes('application/json'))
            return undefined

        try {
            const payload = await response.clone().json() as Partial<CommonResponse<unknown>> & { error?: string }
            return payload.message || payload.error
        }
        catch {
            return undefined
        }
    }

    const throwResponseError = async (response: Response, fallback: string) => {
        const backendMessage = await extractErrorMessage(response)
        throw new Error(mapErrorMessage(response.status, backendMessage, fallback))
    }

    const authorizedFetch = async (url: string, options: RequestInit = {}, retry = true) => {
        const response = await fetch(url, {
            ...options,
            headers: {
                ...getAuthorizationHeader(),
                ...(options.headers || {}),
            },
        })

        if (response.status !== 401 || !retry)
            return response

        if (!refreshTokenState.value)
            return response

        try {
            const refreshed = await requestAuthToken({
                grantType: 'refresh_token',
                refreshToken: refreshTokenState.value,
            })
            setTokenData(refreshed)
        }
        catch {
            clearTokenData()
            return response
        }

        return fetch(url, {
            ...options,
            headers: {
                ...getAuthorizationHeader(),
                ...(options.headers || {}),
            },
        })
    }

    // 通用请求封装
    const request = async <T>(url: string, options: RequestInit = {}): Promise<T> => {
        const response = await authorizedFetch(`${baseURL}${url}`, {
            ...options,
            headers: {
                'Content-Type': 'application/json',
                ...options.headers,
            },
        })

        if (!response.ok) {
            await throwResponseError(response, '请求失败')
        }

        const result: CommonResponse<T> = await response.json()

        if (result.code !== 200) {
            throw new Error(result.message || '请求失败')
        }

        return result.data
    }

    async function requestAuthToken(params: {
        grantType: 'password' | 'refresh_token'
        username?: string
        password?: string
        refreshToken?: string
    }): Promise<UserAuthTokenResponse> {
        const body = new URLSearchParams()
        body.append('grant_type', params.grantType)
        if (params.username)
            body.append('username', params.username)
        if (params.password)
            body.append('password', params.password)
        if (params.refreshToken)
            body.append('refresh_token', params.refreshToken)

        const response = await fetch(`${baseURL}/auth/token`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
            },
            body,
        })

        if (!response.ok) {
            await throwResponseError(response, '登录失败')
        }

        const raw = await response.json() as UserAuthTokenRawResponse
        return {
            accessToken: raw.access_token,
            refreshToken: raw.refresh_token,
            tokenType: raw.token_type,
            expiresIn: raw.expires_in,
        }
    }

    // ==================== Auth API ====================

    const loginByPassword = async (username: string, password: string): Promise<UserAuthTokenResponse> => {
        return requestAuthToken({
            grantType: 'password',
            username,
            password,
        })
    }

    const refreshToken = async (refreshTokenValue: string): Promise<UserAuthTokenResponse> => {
        return requestAuthToken({
            grantType: 'refresh_token',
            refreshToken: refreshTokenValue,
        })
    }

    const getCurrentUser = async (): Promise<UserResponse> => {
        return request<UserResponse>('/users/me')
    }

    const getCurrentUserAccess = async (): Promise<UserAccessResponse> => {
        return request<UserAccessResponse>('/users/me/access')
    }

    const registerUser = async (payload: UserRegisterRequest): Promise<UserResponse> => {
        return request<UserResponse>('/auth/register', {
            method: 'POST',
            body: JSON.stringify(payload),
        })
    }

    // ==================== LiDAR API ====================

    /**
     * 导入 PCAP 文件
     */
    const importLidarPcap = async (file: File, downsampleRatio?: number): Promise<LaserLidarImportResponse> => {
        const formData = new FormData()
        formData.append('pcapFile', file)
        if (downsampleRatio && downsampleRatio > 1) {
            formData.append('downsampleRatio', String(downsampleRatio))
        }

        const response = await authorizedFetch(`${baseURL}/lidar/laser/import`, {
            method: 'POST',
            body: formData,
        })

        if (!response.ok) {
            await throwResponseError(response, '导入失败')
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
        if (params.captureFile)
            query.append('captureFile', params.captureFile)
        if (params.startTime)
            query.append('startTime', params.startTime)
        if (params.endTime)
            query.append('endTime', params.endTime)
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
        if (params.frameIndexStart !== undefined)
            query.append('frameIndexStart', String(params.frameIndexStart))
        if (params.frameIndexEnd !== undefined)
            query.append('frameIndexEnd', String(params.frameIndexEnd))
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
        startTime?: number
        endTime?: number
        page?: number
        pageSize?: number
    }): Promise<PageResponse<LaserLidarPointResponse>> => {
        const query = new URLSearchParams()
        if (params.scanId)
            query.append('scanId', String(params.scanId))
        if (params.frameId)
            query.append('frameId', String(params.frameId))
        if (params.startTime !== undefined)
            query.append('startTime', String(params.startTime))
        if (params.endTime !== undefined)
            query.append('endTime', String(params.endTime))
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

        const response = await authorizedFetch(`${baseURL}/gnss/upload`, {
            method: 'POST',
            body: formData,
        })

        if (!response.ok) {
            await throwResponseError(response, '上传失败')
        }

        const result: CommonResponse<GnssParseResult> = await response.json()

        if (result.code !== 200) {
            throw new Error(result.message || '上传失败')
        }

        return result.data
    }

    /**
     * 获取所有 GNSS 数据
     */
    const listAllGnssData = async (): Promise<GnssData[]> => {
        return request<GnssData[]>('/gnss/data')
    }

    /**
     * 分页查询 GNSS 数据
     */
    const listGnssDataPaged = async (params: {
        startTime?: string
        endTime?: string
        page?: number
        pageSize?: number
    }): Promise<PageResponse<GnssData>> => {
        const query = new URLSearchParams()
        if (params.startTime)
            query.append('startTime', params.startTime)
        if (params.endTime)
            query.append('endTime', params.endTime)
        query.append('page', String(params.page ?? 1))
        query.append('size', String(params.pageSize ?? 20))
        return request<PageResponse<GnssData>>(`/gnss/data/paged?${query}`)
    }

    /**
     * 获取 GNSS 数据总数
     */
    const getGnssDataCount = async (): Promise<number> => {
        return request<number>('/gnss/data/count')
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
     * 获取下采样的 GNSS 时间戳列表（每分钟一个）
     */
    const listGnssTimestamps = async (): Promise<string[]> => {
        return request<string[]>('/gnss/data/timestamps')
    }

    /**
     * 获取 GNSS 列表（前端分页模拟）
     * @deprecated 建议直接使用 listAllGnssData 并在前端处理分页
     */
    const getGnssList = async (params: { page: number, pageSize: number }) => {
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

        const response = await authorizedFetch(`${baseURL}/lidar/mw/import`, {
            method: 'POST',
            body: formData,
        })

        if (!response.ok) {
            await throwResponseError(response, '导入失败')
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
        if (params.fileName)
            query.append('fileName', params.fileName)
        if (params.startTime)
            query.append('startTime', params.startTime)
        if (params.endTime)
            query.append('endTime', params.endTime)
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
        if (params.measCounterStart !== undefined)
            query.append('measCounterStart', String(params.measCounterStart))
        if (params.measCounterEnd !== undefined)
            query.append('measCounterEnd', String(params.measCounterEnd))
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
     * 分页查询导出任务
     */
    const listExportTasks = async (params: {
        page?: number
        pageSize?: number
        status?: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED' | ''
        taskName?: string
    }): Promise<PageResponse<ExportTaskResponse>> => {
        const query = new URLSearchParams()
        query.append('page', String(params.page || 1))
        query.append('size', String(params.pageSize || 20))
        if (params.status)
            query.append('status', params.status)
        if (params.taskName)
            query.append('taskName', params.taskName)
        return request<PageResponse<ExportTaskResponse>>(`/exports/tasks?${query}`)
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
        const response = await authorizedFetch(`${baseURL}/exports/tasks/${taskId}/download`)
        if (!response.ok) {
            await throwResponseError(response, '下载失败')
        }
        return response.blob()
    }

    // ==================== Video Process API (Python backend) ====================

    const pyApiBase = '/py-api'

    const toUnixSeconds = (value?: number) => {
        if (value === undefined || Number.isNaN(value)) {
            return Math.floor(Date.now() / 1000)
        }
        if (value > 1e12) {
            return Math.floor(value / 1000)
        }
        return Math.floor(value)
    }

    const createVideoProcess = async (payload: VideoProcessCreateRequest): Promise<VideoProcessPublic> => {
        const formData = new FormData()
        formData.append('file', payload.file)
        formData.append('file_mtime', String(toUnixSeconds(payload.fileMtime ?? payload.file.lastModified)))
        if (payload.quality !== undefined)
            formData.append('quality', String(payload.quality))
        if (payload.frameInterval !== undefined)
            formData.append('frame_interval', String(payload.frameInterval))

        const response = await fetch(`${pyApiBase}/video/process`, {
            method: 'POST',
            body: formData,
        })

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}: ${response.statusText}`)
        }

        const result: CommonResponse<VideoProcessPublic> = await response.json()
        if (result.code !== 200) {
            throw new Error(result.message || '视频上传失败')
        }
        return result.data
    }

    const batchCreateVideoProcess = async (
        files: File[],
        params: { quality?: number, frameInterval?: number } = {},
    ): Promise<VideoProcessPublic[]> => {
        const formData = new FormData()
        for (const file of files) {
            formData.append('files', file)
        }
        const mtimes = files.map(f => toUnixSeconds(f.lastModified))
        formData.append('file_mtimes', JSON.stringify(mtimes))
        if (params.quality !== undefined)
            formData.append('quality', String(params.quality))
        if (params.frameInterval !== undefined)
            formData.append('frame_interval', String(params.frameInterval))

        const response = await fetch(`${pyApiBase}/video/process/batch`, {
            method: 'POST',
            body: formData,
        })

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}: ${response.statusText}`)
        }

        const result: CommonResponse<VideoProcessPublic[]> = await response.json()
        if (result.code !== 200) {
            throw new Error(result.message || '批量上传失败')
        }
        return result.data || []
    }

    const uploadVideoForProcessing = async (file: File, params: VideoUploadParams = {}): Promise<VideoProcessPublic> => {
        return createVideoProcess({
            file,
            quality: params.quality,
            frameInterval: params.frameInterval,
        })
    }

    const listVideoProcesses = async (params?: { status?: string } | string): Promise<VideoProcessPublic[]> => {
        const status = typeof params === 'string' ? params : params?.status
        const query = status ? `?status=${encodeURIComponent(status)}` : ''
        const response = await fetch(`${pyApiBase}/video/processes${query}`)
        if (!response.ok)
            throw new Error(`HTTP ${response.status}: ${response.statusText}`)
        const result: CommonResponse<VideoProcessPublic[]> = await response.json()
        if (result.code !== 200)
            throw new Error(result.message || '查询失败')
        return result.data || []
    }

    const getVideoProcess = async (processId: number): Promise<VideoProcessPublic> => {
        const response = await fetch(`${pyApiBase}/video/processes/${processId}`)
        if (!response.ok)
            throw new Error(`HTTP ${response.status}: ${response.statusText}`)
        const result: CommonResponse<VideoProcessPublic> = await response.json()
        if (result.code !== 200)
            throw new Error(result.message || '查询失败')
        return result.data
    }

    const cancelVideoProcess = async (processId: number): Promise<VideoProcessPublic> => {
        const response = await fetch(`${pyApiBase}/video/processes/${processId}/cancel`, { method: 'POST' })
        if (!response.ok)
            throw new Error(`HTTP ${response.status}: ${response.statusText}`)
        const result: CommonResponse<VideoProcessPublic> = await response.json()
        if (result.code !== 200)
            throw new Error(result.message || '取消失败')
        return result.data
    }

    // ==================== Video Time Range API (Java backend) ====================

    /**
     * 获取有帧数据的日期列表（用于时间段回放的日期选择器）
     */
    const listVideoDates = async (): Promise<string[]> => {
        try {
            const resp = await fetch(`${baseURL}/video/dates`)
            const json = await resp.json()
            return json.success ? json.data : []
        } catch {
            return []
        }
    }

    /**
     * 获取指定日期的2分钟时间段切片列表
     */
    const listVideoTimeSlots = async (date: string): Promise<VideoTimeSlot[]> => {
        try {
            const resp = await fetch(`${baseURL}/video/time-slots?date=${encodeURIComponent(date)}`)
            const json = await resp.json()
            return json.success ? json.data : []
        } catch {
            return []
        }
    }

    return {
    // Auth
        loginByPassword,
        refreshToken,
        registerUser,
        getCurrentUser,
        getCurrentUserAccess,

        // LiDAR
        importLidarPcap,
        getLidarScan,
        listLidarScans,
        listLidarFrames,
        listLidarPoints,

        // GNSS
        uploadGnssFile,
        listAllGnssData,
        listGnssDataPaged,
        getGnssDataCount,
        getGnssDataById,
        listGnssDataByTimeRange,
        deleteAllGnssData,
        listGnssTimestamps,
        getGnssList,
        clearGnssData,

        // Millimeter Wave
        importMillimeterWaveFile,
        listMillimeterWaveScans,
        listMillimeterWaveFrames,

        // Export
        createExportTask,
        listExportTasks,
        getExportTask,
        downloadExportTask,

        // Video Process (Python)
        createVideoProcess,
        batchCreateVideoProcess,
        uploadVideoForProcessing,
        listVideoProcesses,
        getVideoProcess,
        cancelVideoProcess,

        // Video Time Range (Java)
        listVideoDates,
        listVideoTimeSlots,
        // RBAC - Roles
        listRoles: async () => request<RoleResponse[]>('/admin/roles'),
        getRole: async (id: number) => request<RoleResponse>(`/admin/roles/${id}`),
        createRole: async (payload: { code: string, name: string, description?: string }) =>
            request<RoleResponse>('/admin/roles', { method: 'POST', body: JSON.stringify(payload) }),
        updateRole: async (id: number, payload: { name: string, description?: string }) =>
            request<RoleResponse>(`/admin/roles/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
        deleteRole: async (id: number) => request<void>(`/admin/roles/${id}`, { method: 'DELETE' }),
        getRolePermissions: async (id: number) => request<PermissionResponse[]>(`/admin/roles/${id}/permissions`),
        assignRolePermissions: async (id: number, permissionIds: number[]) =>
            request<PermissionResponse[]>(`/admin/roles/${id}/permissions`, { method: 'PUT', body: JSON.stringify({ permissionIds }) }),

        // RBAC - Permissions
        listPermissions: async () => request<PermissionResponse[]>('/admin/permissions'),
        getPermission: async (id: number) => request<PermissionResponse>(`/admin/permissions/${id}`),
        createPermission: async (payload: { code: string, name: string, description?: string }) =>
            request<PermissionResponse>('/admin/permissions', { method: 'POST', body: JSON.stringify(payload) }),
        updatePermission: async (id: number, payload: { name: string, description?: string }) =>
            request<PermissionResponse>(`/admin/permissions/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
        deletePermission: async (id: number) => request<void>(`/admin/permissions/${id}`, { method: 'DELETE' }),

        // RBAC - Users (Admin)
        listUsers: async (params: { page?: number, pageSize?: number, username?: string }) => {
            const query = new URLSearchParams()
            query.append('page', String(params.page || 1))
            query.append('pageSize', String(params.pageSize || 20))
            if (params.username)
                query.append('username', params.username)
            return request<PageResponse<UserResponse>>(`/admin/users?${query}`)
        },
        getUser: async (id: number) => request<UserResponse>(`/admin/users/${id}`),
        updateUser: async (id: number, payload: { email?: string, password?: string }) =>
            request<UserResponse>(`/admin/users/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
        deleteUser: async (id: number) => request<void>(`/admin/users/${id}`, { method: 'DELETE' }),
        getUserRoles: async (id: number) => request<RoleResponse[]>(`/admin/users/${id}/roles`),
        assignUserRoles: async (id: number, roleIds: number[]) =>
            request<{ roles: RoleResponse[] }>(`/admin/users/${id}/roles`, { method: 'PUT', body: JSON.stringify({ roleIds }) }),

        // RBAC - Audit
        listAuditLogs: async (params: { page?: number, pageSize?: number, action?: string, userId?: number }) => {
            const query = new URLSearchParams()
            query.append('page', String(params.page || 1))
            query.append('pageSize', String(params.pageSize || 20))
            if (params.action)
                query.append('action', params.action)
            if (params.userId)
                query.append('userId', String(params.userId))
            return request<PageResponse<AuditLogResponse>>(`/admin/audit-logs?${query}`)
        },
        listLoginLogs: async (params: { page?: number, pageSize?: number, username?: string, status?: string }) => {
            const query = new URLSearchParams()
            query.append('page', String(params.page || 1))
            query.append('pageSize', String(params.pageSize || 20))
            if (params.username)
                query.append('username', params.username)
            if (params.status)
                query.append('status', params.status)
            return request<PageResponse<LoginLogResponse>>(`/admin/login-logs?${query}`)
        },
    }
}

// 导出类型供组件使用
export type {
    AuditLogResponse,
    ExportDataset,
    ExportMode,
    ExportTaskCreateRequest,
    ExportTaskResponse,
    GnssData,
    GnssParseResult,
    LaserLidarFrameResponse,
    LaserLidarImportResponse,
    LaserLidarPointResponse,
    LaserLidarScanResponse,
    LoginLogResponse,
    MillimeterWaveLidarFrameResponse,
    MillimeterWaveLidarImportResponse,
    MillimeterWaveLidarScanResponse,
    PageResponse,
    PermissionResponse,
    RoleResponse,
    UserAccessResponse,
    UserAuthTokenResponse,
    UserRegisterRequest,
    UserResponse,
    VideoProcessCreateRequest,
    VideoProcessPublic,
    VideoProcessResponse,
    VideoTimeSlot,
    VideoUploadParams,
}
