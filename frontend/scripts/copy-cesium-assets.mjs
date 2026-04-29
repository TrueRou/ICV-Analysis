import { cpSync, existsSync, mkdirSync } from 'node:fs'
import { resolve } from 'node:path'

const cesiumBuild = resolve('node_modules/cesium/Build/Cesium')
const outputDir = resolve('public/cesium')

if (!existsSync(outputDir)) {
    mkdirSync(outputDir, { recursive: true })
}

const dirs = ['Assets', 'ThirdParty', 'Workers', 'Widgets']

for (const dir of dirs) {
    const src = resolve(cesiumBuild, dir)
    if (existsSync(src)) {
        cpSync(src, resolve(outputDir, dir), { recursive: true })
    }
}

console.log('Cesium static assets copied to public/cesium/')
