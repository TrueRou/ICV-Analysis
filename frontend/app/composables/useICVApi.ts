/**
 * 统一 ICV API 接口封装
 * 集中管理 LiDAR、GNSS、RBAC 和导出任务请求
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

interface UserRegisterRequest { username: string; password: string; email: string }
interface UserResponse { id: number; username: string; email: string }
interface RoleResponse { id: number; code: string; name: string; description?: string }
interface PermissionResponse { id: number; code: string; name: string; description?: string }
interface UserAccessResponse { userId: number; username: string; roles: RoleResponse[]; permissions: string[] }
interface PageResponse<T> { page: number; size: number; total: number; items: T[] }

interface LaserLidarImportResponse { scanId: number; captureFile: string; importedPackets: number; importedPoints: number; importedFrames: number; observedDifopPackets: number; motorRpm: number; horizontalCorrectionA1Deg: number; horizontalCorrectionA2Deg: number; horizontalCorrectionA3Deg: number; horizontalCorrectionA4Deg: number; echoMode: string }
interface LaserLidarScanResponse { id: number; captureFile: string; motorRpm: number; echoMode: string; horizontalCorrectionA1Deg: number; horizontalCorrectionA2Deg: number; horizontalCorrectionA3Deg: number; horizontalCorrectionA4Deg: number; importedPackets: number; importedPoints: number; importedFrames: number; observedDifopPackets: number; startedAt: string; endedAt: string; createdAt: string }
interface LaserLidarFrameResponse { id: number; scanId: number; frameIndex: number; packetIndex: number; pointCount: number; packetUtcTime: string; pcapTimestamp: string; azimuthStartDeg: number; azimuthEndDeg: number; createdAt: string }
interface LaserLidarPointResponse { id: number; scanId: number; frameId: number; packetIndex: number; blockIndex: number; channelIndex: number; returnIndex: number; echoMode: string; deviceTimestampUs: number; packetUtcTime: string; firingTimeUtc: string; realTimestampUs: number; rawDistance: number; distanceMeters: number; intensity: number; relativeAzimuthDeg: number; horizontalCorrectionDeg: number; correctedAzimuthDeg: number; verticalAngleDeg: number; xxMeters: number; yyMeters: number; zzMeters: number }
interface GnssData { id: number; timestamp: string; header: string; gpsWeek: number; gpsTime: number; heading: number; pitch: number; roll: number; gyroX: number; gyroY: number; gyroZ: number; accX: number; accY: number; accZ: number; latitude: number; longitude: number; altitude: number; ve: number; vn: number; vu: number; v: number; nsv1: number; nsv2: number; status: number; age: number; warning: number; cs: string; crlf: string; rawData: string; createdAt: string }
interface GnssParseResult { filename: string; totalLines: number; successCount: number; failedCount: number; duplicateCount: number; savedCount: number; errors?: Array<{ lineNumber: number; lineContent: string; errorMessage: string }> }
interface MillimeterWaveLidarImportResponse { scanId: number; fileName: string; sensorId: number; totalFrames: number; objectsStored: number; status: string; totalObjectsInFile: number; samplingRatio: number; recommendedSamplingRatio: number }
interface MillimeterWaveLidarScanResponse { id: number; fileName: string; sensorId: number; totalFrames: number; objectsStored: number; status: string; createdAt: string }
interface MillimeterWaveLidarFrameResponse { id: number; scanId: number; timestamp: string; measCounter: number; nofObjects: number; interfaceVersion: number; objectId: number; distLong: number; distLat: number; vrelLong: number; vrelLat: number; rcs: number; dynProp: number; distLongRms: number; distLatRms: number; vrelLongRms: number; vrelLatRms: number; arelLongRms: number; arelLatRms: number; orientationRms: number; probOfExist: number; measState: number; arelLong: number; arelLat: number; orientationAngle: number; objectLength: number; objectWidth: number; objectClass: number; collisionWarning: number; createdAt: string }

type ExportDataset = 'gnss.data' | 'lidar.scan' | 'lidar.frame' | 'lidar.point' | 'mmwave.scan' | 'mmwave.object'
type ExportMode = 'summary' | 'detail'
interface ExportTaskCreateRequest { taskName: string; dataType: 'gnss' | 'lidar' | 'mmwave'; dataset?: ExportDataset; mode?: ExportMode; sourceTable?: string; timeColumn?: string; filters?: Record<string, unknown>; fields: string[]; startTime?: string; endTime?: string; batchSize?: number }
interface ExportTaskResponse { id: number; userId: number; taskName: string; dataType: string; dataset?: ExportDataset; mode?: ExportMode; status: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED'; fields: string[]; filters?: Record<string, unknown>; sourceTable: string; timeColumn: string; startTime?: string; endTime?: string; fileName?: string; downloadUrl?: string; errorMessage?: string; createdAt: string; updatedAt: string; finishedAt?: string }

export const useICVApi = () => {
  const config = useRuntimeConfig()
  const baseURL = config.public.apiBase || 'http://localhost:8100'
  const authStorageKey = 'icv.auth'
  const accessToken = useState<string | null>('auth.accessToken', () => null)
  const refreshTokenState = useState<string | null>('auth.refreshToken', () => null)
  const expiresAt = useState<number>('auth.expiresAt', () => 0)

  const getAuthorizationHeader = () => accessToken.value ? { Authorization: `Bearer ${accessToken.value}` } : {}

  const setTokenData = (payload: UserAuthTokenResponse) => {
    accessToken.value = payload.accessToken
    refreshTokenState.value = payload.refreshToken
    expiresAt.value = Date.now() + payload.expiresIn * 1000
    if (import.meta.client) localStorage.setItem(authStorageKey, JSON.stringify({ accessToken: payload.accessToken, refreshToken: payload.refreshToken, expiresAt: expiresAt.value }))
  }

  const clearTokenData = () => {
    accessToken.value = null
    refreshTokenState.value = null
    expiresAt.value = 0
    if (import.meta.client) localStorage.removeItem(authStorageKey)
  }

  const extractErrorMessage = async (response: Response) => {
    const contentType = response.headers.get('content-type') || ''
    if (!contentType.includes('application/json')) return undefined
    try { const payload = await response.clone().json() as Partial<CommonResponse<unknown>> & { error?: string }; return payload.message || payload.error } catch { return undefined }
  }

  const throwResponseError = async (response: Response, fallback: string) => {
    const backendMessage = await extractErrorMessage(response)
    throw new Error(backendMessage || (response.status === 401 ? '用户名或密码错误' : response.status === 403 ? '当前账号没有权限执行该操作' : response.status >= 500 ? '服务器繁忙，请稍后重试' : fallback))
  }

  const requestAuthToken = async (params: { grantType: 'password' | 'refresh_token'; username?: string; password?: string; refreshToken?: string }): Promise<UserAuthTokenResponse> => {
    const body = new URLSearchParams(); body.append('grant_type', params.grantType); if (params.username) body.append('username', params.username); if (params.password) body.append('password', params.password); if (params.refreshToken) body.append('refresh_token', params.refreshToken)
    const response = await fetch(`${baseURL}/auth/token`, { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body })
    if (!response.ok) await throwResponseError(response, '登录失败')
    const raw = await response.json() as UserAuthTokenRawResponse
    return { accessToken: raw.access_token, refreshToken: raw.refresh_token, tokenType: raw.token_type, expiresIn: raw.expires_in }
  }

  const authorizedFetch = async (url: string, options: RequestInit = {}, retry = true) => {
    const response = await fetch(url, { ...options, headers: { ...getAuthorizationHeader(), ...(options.headers || {}) } })
    if (response.status !== 401 || !retry || !refreshTokenState.value) return response
    try { setTokenData(await requestAuthToken({ grantType: 'refresh_token', refreshToken: refreshTokenState.value })) } catch { clearTokenData(); return response }
    return fetch(url, { ...options, headers: { ...getAuthorizationHeader(), ...(options.headers || {}) } })
  }

  const request = async <T>(url: string, options: RequestInit = {}): Promise<T> => {
    const response = await authorizedFetch(`${baseURL}${url}`, { ...options, headers: { 'Content-Type': 'application/json', ...options.headers } })
    if (!response.ok) await throwResponseError(response, '请求失败')
    const result = await response.json() as CommonResponse<T>
    if (result.code !== 200) throw new Error(result.message || '请求失败')
    return result.data
  }

  const loginByPassword = (username: string, password: string) => requestAuthToken({ grantType: 'password', username, password })
  const refreshToken = (refreshTokenValue: string) => requestAuthToken({ grantType: 'refresh_token', refreshToken: refreshTokenValue })
  const getCurrentUser = () => request<UserResponse>('/users/me')
  const getCurrentUserAccess = () => request<UserAccessResponse>('/users/me/access')
  const pageUsers = (params: { page?: number; size?: number; keyword?: string }) => { const q = new URLSearchParams(); q.append('page', String(params.page || 1)); q.append('size', String(params.size || 20)); if (params.keyword) q.append('keyword', params.keyword); return request<PageResponse<UserResponse>>(`/admin/users?${q}`) }
  const getUserAccess = (userId: number) => request<UserAccessResponse>(`/admin/users/${userId}/access`)
  const getUserAccessById = getUserAccess
  const registerUser = (payload: UserRegisterRequest) => request<UserResponse>('/auth/register', { method: 'POST', body: JSON.stringify(payload) })

  const listRoles = () => request<RoleResponse[]>('/admin/roles')
  const pageRoles = (params: { page?: number; size?: number; keyword?: string }) => { const q = new URLSearchParams(); q.append('page', String(params.page || 1)); q.append('size', String(params.size || 20)); if (params.keyword) q.append('keyword', params.keyword); return request<PageResponse<RoleResponse>>(`/admin/roles/page?${q}`) }
  const getRoleDetail = (roleId: number) => request<RoleResponse>(`/admin/roles/${roleId}`)
  const createRole = (payload: { code: string; name: string; description?: string }) => request<RoleResponse>('/admin/roles', { method: 'POST', body: JSON.stringify(payload) })
  const updateRole = (roleId: number, payload: { code: string; name: string; description?: string }) => request<RoleResponse>(`/admin/roles/${roleId}`, { method: 'PUT', body: JSON.stringify(payload) })
  const deleteRole = (roleId: number) => request<void>(`/admin/roles/${roleId}`, { method: 'DELETE' })
  const listRolePermissions = (roleId: number) => request<PermissionResponse[]>(`/admin/roles/${roleId}/permissions`)
  const replaceRolePermissions = (roleId: number, permissionIds: number[]) => request<PermissionResponse[]>(`/admin/roles/${roleId}/permissions`, { method: 'PUT', body: JSON.stringify({ permissionIds }) })
  const bindRolePermission = (roleId: number, permissionId: number) => request<PermissionResponse[]>(`/admin/roles/${roleId}/permissions/${permissionId}`, { method: 'POST' })
  const unbindRolePermission = (roleId: number, permissionId: number) => request<PermissionResponse[]>(`/admin/roles/${roleId}/permissions/${permissionId}`, { method: 'DELETE' })

  const listPermissions = () => request<PermissionResponse[]>('/admin/permissions')
  const pagePermissions = (params: { page?: number; size?: number; keyword?: string }) => { const q = new URLSearchParams(); q.append('page', String(params.page || 1)); q.append('size', String(params.size || 20)); if (params.keyword) q.append('keyword', params.keyword); return request<PageResponse<PermissionResponse>>(`/admin/permissions/page?${q}`) }
  const getPermissionDetail = (permissionId: number) => request<PermissionResponse>(`/admin/permissions/${permissionId}`)
  const createPermission = (payload: { code: string; name: string; description?: string }) => request<PermissionResponse>('/admin/permissions', { method: 'POST', body: JSON.stringify(payload) })
  const updatePermission = (permissionId: number, payload: { code: string; name: string; description?: string }) => request<PermissionResponse>(`/admin/permissions/${permissionId}`, { method: 'PUT', body: JSON.stringify(payload) })
  const deletePermission = (permissionId: number) => request<void>(`/admin/permissions/${permissionId}`, { method: 'DELETE' })
  const assignUserRoles = (userId: number, roleIds: number[]) => request<UserAccessResponse>(`/admin/users/${userId}/roles`, { method: 'PUT', body: JSON.stringify({ roleIds }) })

  // original business APIs remain here
  const importLidarPcap = async (file: File, maxPackets?: number) => { const formData = new FormData(); formData.append('pcapFile', file); if (maxPackets) formData.append('maxPackets', String(maxPackets)); const response = await authorizedFetch(`${baseURL}/lidar/laser/import`, { method: 'POST', body: formData }); if (!response.ok) await throwResponseError(response, '导入失败'); const result = await response.json() as CommonResponse<LaserLidarImportResponse>; if (result.code !== 200) throw new Error(result.message || '导入失败'); return result.data }
  const getLidarScan = (scanId: number) => request<LaserLidarScanResponse>(`/lidar/laser/scans/${scanId}`)
  const listLidarScans = (params: { captureFile?: string; startTime?: string; endTime?: string; page?: number; pageSize?: number }) => { const q = new URLSearchParams(); if (params.captureFile) q.append('captureFile', params.captureFile); if (params.startTime) q.append('startTime', params.startTime); if (params.endTime) q.append('endTime', params.endTime); q.append('page', String(params.page || 1)); q.append('size', String(params.pageSize || 20)); return request<PageResponse<LaserLidarScanResponse>>(`/lidar/laser/scans?${q}`) }
  const listLidarFrames = (params: { scanId: number; frameIndexStart?: number; frameIndexEnd?: number; page?: number; pageSize?: number }) => { const q = new URLSearchParams(); q.append('scanId', String(params.scanId)); if (params.frameIndexStart !== undefined) q.append('frameIndexStart', String(params.frameIndexStart)); if (params.frameIndexEnd !== undefined) q.append('frameIndexEnd', String(params.frameIndexEnd)); q.append('page', String(params.page || 1)); q.append('size', String(params.pageSize || 20)); return request<PageResponse<LaserLidarFrameResponse>>(`/lidar/laser/frames?${q}`) }
  const listLidarPoints = (params: { scanId?: number; frameId?: number; channelIndex?: number; startTime?: string; endTime?: string; page?: number; pageSize?: number }) => { const q = new URLSearchParams(); if (params.scanId) q.append('scanId', String(params.scanId)); if (params.frameId) q.append('frameId', String(params.frameId)); if (params.channelIndex !== undefined) q.append('channelIndex', String(params.channelIndex)); if (params.startTime) q.append('startTime', params.startTime); if (params.endTime) q.append('endTime', params.endTime); q.append('page', String(params.page || 1)); q.append('size', String(params.pageSize || 100)); return request<PageResponse<LaserLidarPointResponse>>(`/lidar/laser/points?${q}`) }
  const uploadGnssFile = async (file: File) => { const formData = new FormData(); formData.append('file', file); const response = await authorizedFetch(`${baseURL}/gnss/upload`, { method: 'POST', body: formData }); if (!response.ok) await throwResponseError(response, '上传失败'); const result = await response.json() as CommonResponse<GnssParseResult>; if (result.code !== 200) throw new Error(result.message || '上传失败'); return result.data }
  const listAllGnssData = () => request<GnssData[]>('/gnss/data')
  const getGnssDataById = (id: number) => request<GnssData>(`/gnss/data/${id}`)
  const listGnssDataByTimeRange = (startTime: string, endTime: string) => { const q = new URLSearchParams(); q.append('startTime', startTime); q.append('endTime', endTime); return request<GnssData[]>(`/gnss/data/range?${q}`) }
  const deleteAllGnssData = () => request<{ deletedCount: number }>('/gnss/data', { method: 'DELETE' })
  const getGnssList = async (params: { page: number; pageSize: number }) => { const allData = await listAllGnssData(); const start = (params.page - 1) * params.pageSize; const end = start + params.pageSize; return { records: allData.slice(start, end), total: allData.length } }
  const clearGnssData = deleteAllGnssData
  const importMillimeterWaveFile = async (file: File, sensorId = 0, samplingRatio = 1) => { const formData = new FormData(); formData.append('file', file); formData.append('sensorId', String(sensorId)); formData.append('samplingRatio', String(samplingRatio)); const response = await authorizedFetch(`${baseURL}/lidar/mw/import`, { method: 'POST', body: formData }); if (!response.ok) await throwResponseError(response, '导入失败'); const result = await response.json() as CommonResponse<MillimeterWaveLidarImportResponse>; if (result.code !== 200) throw new Error(result.message || '导入失败'); return result.data }
  const listMillimeterWaveScans = (params: { fileName?: string; startTime?: string; endTime?: string; page?: number; pageSize?: number }) => { const q = new URLSearchParams(); if (params.fileName) q.append('fileName', params.fileName); if (params.startTime) q.append('startTime', params.startTime); if (params.endTime) q.append('endTime', params.endTime); q.append('page', String(params.page || 1)); q.append('size', String(params.pageSize || 20)); return request<PageResponse<MillimeterWaveLidarScanResponse>>(`/lidar/mw/scans?${q}`) }
  const listMillimeterWaveFrames = (params: { scanId: number; measCounterStart?: number; measCounterEnd?: number; page?: number; pageSize?: number }) => { const q = new URLSearchParams(); q.append('scanId', String(params.scanId)); if (params.measCounterStart !== undefined) q.append('measCounterStart', String(params.measCounterStart)); if (params.measCounterEnd !== undefined) q.append('measCounterEnd', String(params.measCounterEnd)); q.append('page', String(params.page || 1)); q.append('size', String(params.pageSize || 20)); return request<PageResponse<MillimeterWaveLidarFrameResponse>>(`/lidar/mw/frames?${q}`) }
  const createExportTask = (payload: ExportTaskCreateRequest) => request<ExportTaskResponse>('/exports/tasks', { method: 'POST', body: JSON.stringify(payload) })
  const listExportTasks = (params: { page?: number; pageSize?: number; status?: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED' | ''; taskName?: string }) => { const q = new URLSearchParams(); q.append('page', String(params.page || 1)); q.append('size', String(params.pageSize || 20)); if (params.status) q.append('status', params.status); if (params.taskName) q.append('taskName', params.taskName); return request<PageResponse<ExportTaskResponse>>(`/exports/tasks?${q}`) }
  const getExportTask = (taskId: number) => request<ExportTaskResponse>(`/exports/tasks/${taskId}`)
  const downloadExportTask = async (taskId: number) => { const response = await authorizedFetch(`${baseURL}/exports/tasks/${taskId}/download`); if (!response.ok) await throwResponseError(response, '下载失败'); return response.blob() }

  return { loginByPassword, refreshToken, registerUser, getCurrentUser, getCurrentUserAccess, pageUsers, getUserAccess, getUserAccessById, listRoles, pageRoles, getRoleDetail, createRole, updateRole, deleteRole, listRolePermissions, replaceRolePermissions, bindRolePermission, unbindRolePermission, listPermissions, pagePermissions, getPermissionDetail, createPermission, updatePermission, deletePermission, assignUserRoles, importLidarPcap, getLidarScan, listLidarScans, listLidarFrames, listLidarPoints, uploadGnssFile, listAllGnssData, getGnssDataById, listGnssDataByTimeRange, deleteAllGnssData, getGnssList, clearGnssData, importMillimeterWaveFile, listMillimeterWaveScans, listMillimeterWaveFrames, createExportTask, listExportTasks, getExportTask, downloadExportTask }
}

export type { LaserLidarImportResponse, LaserLidarScanResponse, LaserLidarFrameResponse, LaserLidarPointResponse, GnssData, GnssParseResult, MillimeterWaveLidarImportResponse, MillimeterWaveLidarScanResponse, MillimeterWaveLidarFrameResponse, ExportTaskCreateRequest, UserRegisterRequest, ExportTaskResponse, ExportDataset, ExportMode, UserAuthTokenResponse, UserResponse, RoleResponse, PermissionResponse, UserAccessResponse, PageResponse }
