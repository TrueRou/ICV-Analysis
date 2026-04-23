export type MonitorMode = 'realtime' | 'playback' | 'analysis'

export type VehicleStatus = '巡航中' | '减速观察' | '停车校验'

export type VideoPlaybackState = 'idle' | 'connecting' | 'playing' | 'paused' | 'finished' | 'error'

export interface TrackPoint {
    id: string
    timestamp: string
    lng: number
    lat: number
    heading: number
    speed: number
    status: VehicleStatus
    gnssQuality: 'RTK Fix' | 'RTK Float' | 'GPS'
    note: string
}
