import {
    Ion,
    Viewer,
    createWorldTerrainAsync,
    Cartesian3,
    Math as CesiumMath,
} from 'cesium'
import 'cesium/Build/Cesium/Widgets/widgets.css'

export interface CesiumViewerResult {
    viewer: Viewer
    destroy: () => void
}

export async function useCesiumViewer(container: HTMLElement): Promise<CesiumViewerResult> {
    const config = useRuntimeConfig()
    const token = config.public.cesiumIonToken as string
    if (token) {
        Ion.defaultAccessToken = token
    }

    const terrainProvider = await createWorldTerrainAsync()

    const viewer = new Viewer(container, {
        terrainProvider,
        animation: false,
        timeline: false,
        fullscreenButton: false,
        vrButton: false,
        homeButton: false,
        geocoder: false,
        sceneModePicker: false,
        baseLayerPicker: false,
        navigationHelpButton: false,
        infoBox: false,
        selectionIndicator: false,
        scene3DOnly: false,
        shouldAnimate: false,
    })

    viewer.scene.globe.depthTestAgainstTerrain = true
    viewer.scene.fog.enabled = true
    viewer.scene.globe.enableLighting = true

    viewer.camera.setView({
        destination: Cartesian3.fromDegrees(106.36, 29.55, 5000),
        orientation: {
            heading: CesiumMath.toRadians(0),
            pitch: CesiumMath.toRadians(-45),
            roll: 0,
        },
    })

    function destroy() {
        if (!viewer.isDestroyed()) {
            viewer.destroy()
        }
    }

    return { viewer, destroy }
}
