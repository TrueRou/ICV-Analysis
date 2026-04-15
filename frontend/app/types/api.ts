export interface CommonResponse<T> {
  code: number
  message: string
  data: T
}

export interface UserInfo {
  id: number
  username: string
  email: string
}

export interface UserRole {
  id: number
  code: string
  name: string
  description: string
}

export interface UserAccessInfo {
  userId: number
  username: string
  roles: UserRole[]
  permissions: string[]
}

export interface UserAuthResponse {
  access_token: string
  refresh_token: string
  token_type: string
  expires_in: number
}

export interface GnssDataItem {
  id: number
  timestamp: string
  heading?: number
  latitude?: number
  longitude?: number
  altitude?: number
  v?: number
  ve?: number
  vn?: number
  vu?: number
  status?: number
  nsv1?: number
  nsv2?: number
  rawData?: string
  createdAt?: string
}

export interface PageResponse<T> {
  page: number
  size: number
  total: number
  items: T[]
}

export interface LaserScanItem {
  id: number
  captureFile: string
  importedPoints: number
  importedFrames: number
  createdAt: string
}

export interface MillimeterWaveScanItem {
  id: number
  fileName: string
  totalFrames: number
  objectsStored: number
  status: string
  createdAt: string
}
