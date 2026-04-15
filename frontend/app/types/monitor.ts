export type MonitorMode = 'realtime' | 'playback' | 'analysis'

export type VehicleStatus = '巡航中' | '减速观察' | '停车校验'

export interface TargetDetection {
  id: string
  label: string
  type: 'vehicle' | 'pedestrian' | 'cone' | 'cyclist'
  confidence: number
  distance: number
}

export interface TrackPoint {
  id: string
  timestamp: string
  lng: number
  lat: number
  heading: number
  speed: number
  roadName: string
  status: VehicleStatus
  gnssQuality: 'RTK Fix' | 'RTK Float' | 'GPS'
  note: string
  targets: TargetDetection[]
}
