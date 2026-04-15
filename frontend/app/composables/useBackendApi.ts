import type {
  CommonResponse,
  GnssDataItem,
  LaserScanItem,
  MillimeterWaveScanItem,
  PageResponse,
  UserAccessInfo,
  UserAuthResponse,
  UserInfo
} from '../types/api'

function buildAuthHeaders(token?: string) {
  if (!token) {
    return undefined
  }

  return {
    Authorization: `Bearer ${token}`
  }
}

export function useBackendApi() {
  const config = useRuntimeConfig()
  const baseURL = config.public.apiBase

  async function createToken(username: string, password: string) {
    return await $fetch<UserAuthResponse>('/auth/token', {
      baseURL,
      method: 'POST',
      query: {
        grant_type: 'password',
        username,
        password
      }
    })
  }

  async function getCurrentUser(token: string) {
    return await $fetch<CommonResponse<UserInfo>>('/users/me', {
      baseURL,
      headers: buildAuthHeaders(token)
    })
  }

  async function getCurrentUserAccess(token: string) {
    return await $fetch<CommonResponse<UserAccessInfo>>('/users/me/access', {
      baseURL,
      headers: buildAuthHeaders(token)
    })
  }

  async function getAllGnssData() {
    return await $fetch<CommonResponse<GnssDataItem[]>>('/gnss/data', {
      baseURL
    })
  }

  async function getGnssDataRange(startTime: string, endTime: string) {
    return await $fetch<CommonResponse<GnssDataItem[]>>('/gnss/data/range', {
      baseURL,
      query: {
        startTime,
        endTime
      }
    })
  }

  async function getLaserScans() {
    return await $fetch<CommonResponse<PageResponse<LaserScanItem>>>('/lidar/laser/scans', {
      baseURL,
      query: {
        page: 1,
        size: 5
      }
    })
  }

  async function getMillimeterWaveScans() {
    return await $fetch<CommonResponse<PageResponse<MillimeterWaveScanItem>>>('/lidar/mw/scans', {
      baseURL,
      query: {
        page: 1,
        size: 5
      }
    })
  }

  return {
    baseURL,
    createToken,
    getCurrentUser,
    getCurrentUserAccess,
    getAllGnssData,
    getGnssDataRange,
    getLaserScans,
    getMillimeterWaveScans
  }
}
