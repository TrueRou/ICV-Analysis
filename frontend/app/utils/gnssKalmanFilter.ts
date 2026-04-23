import type { GnssPoint } from '~/composables/usePlaybackWs'

const DEG_TO_RAD = Math.PI / 180
const METERS_TO_DEG_LAT = 1 / 111_320
const metersToDegreesLng = (lat: number) => 1 / (111_320 * Math.cos(lat * DEG_TO_RAD))

interface KalmanState {
  x: Float64Array // [lat, lng, vLat, vLng]
  P: Float64Array // 4x4 covariance (row-major, 16 elements)
  initialized: boolean
  lastTs: number
}

export class GnssKalmanFilter {
  private state: KalmanState
  private readonly qPos: number
  private readonly qVel: number
  private readonly r: number

  constructor(opts?: { qPos?: number; qVel?: number; r?: number }) {
    this.qPos = opts?.qPos ?? 1e-10
    this.qVel = opts?.qVel ?? 1e-8
    this.r = opts?.r ?? 2.5e-9
    this.state = this.freshState()
  }

  filter(point: GnssPoint): GnssPoint {
    const now = Date.now()

    if (!this.state.initialized) {
      this.state.x[0] = point.latitude
      this.state.x[1] = point.longitude
      this.initVelocity(point)
      this.state.initialized = true
      this.state.lastTs = now
      return { ...point }
    }

    const dt = Math.min(Math.max((now - this.state.lastTs) / 1000, 0.01), 2)
    this.state.lastTs = now

    this.predict(dt, point)
    this.update(point.latitude, point.longitude)

    return {
      ...point,
      latitude: this.state.x[0],
      longitude: this.state.x[1],
    }
  }

  reset(): void {
    this.state = this.freshState()
  }

  private freshState(): KalmanState {
    const P = new Float64Array(16)
    P[0] = 1e-6
    P[5] = 1e-6
    P[10] = 1e-4
    P[15] = 1e-4
    return { x: new Float64Array(4), P, initialized: false, lastTs: 0 }
  }

  private initVelocity(point: GnssPoint) {
    if (point.speed > 0.5 && Number.isFinite(point.heading)) {
      const rad = point.heading * DEG_TO_RAD
      const spd = point.speed
      this.state.x[2] = spd * Math.cos(rad) * METERS_TO_DEG_LAT
      this.state.x[3] = spd * Math.sin(rad) * metersToDegreesLng(point.latitude)
    }
  }

  private predict(dt: number, hint: GnssPoint) {
    const { x, P } = this.state

    if (hint.speed > 0.5 && Number.isFinite(hint.heading)) {
      const rad = hint.heading * DEG_TO_RAD
      const spd = hint.speed
      const vLat = spd * Math.cos(rad) * METERS_TO_DEG_LAT
      const vLng = spd * Math.sin(rad) * metersToDegreesLng(x[0])
      x[2] = x[2] * 0.6 + vLat * 0.4
      x[3] = x[3] * 0.6 + vLng * 0.4
    }

    x[0] += x[2] * dt
    x[1] += x[3] * dt

    const dt2 = dt * dt
    P[0] += dt2 * P[10] + dt * (P[2] + P[8]) + this.qPos
    P[1] += dt2 * P[11] + dt * (P[3] + P[9])
    P[4] += dt2 * P[14] + dt * (P[6] + P[12])
    P[5] += dt2 * P[15] + dt * (P[7] + P[13]) + this.qPos
    P[2] += dt * P[10]
    P[3] += dt * P[11]
    P[8] += dt * P[10]
    P[9] += dt * P[11]
    P[6] += dt * P[14]
    P[7] += dt * P[15]
    P[12] += dt * P[14]
    P[13] += dt * P[15]
    P[10] += this.qVel
    P[15] += this.qVel
  }

  private update(zLat: number, zLng: number) {
    const { x, P } = this.state
    const r = this.r

    const s0 = P[0] + r
    const s1 = P[5] + r

    if (s0 <= 0 || s1 <= 0) return

    const k0 = P[0] / s0
    const k1 = P[5] / s1
    const k2 = P[8] / s0
    const k3 = P[13] / s1

    const yLat = zLat - x[0]
    const yLng = zLng - x[1]

    x[0] += k0 * yLat
    x[1] += k1 * yLng
    x[2] += k2 * yLat
    x[3] += k3 * yLng

    P[0] *= (1 - k0)
    P[2] *= (1 - k0)
    P[5] *= (1 - k1)
    P[7] *= (1 - k1)
    P[8] -= k2 * P[0]
    P[10] -= k2 * P[2]
    P[13] -= k3 * P[5]
    P[15] -= k3 * P[7]
  }
}
