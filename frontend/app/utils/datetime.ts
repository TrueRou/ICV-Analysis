const pad2 = (value: number) => String(value).padStart(2, '0')
const pad3 = (value: number) => String(value).padStart(3, '0')

function parseFromArray(parts: number[]): Date | null {
    if (parts.length < 6)
        return null

    const [year, month, day, hour, minute, second, nano] = parts
    const millisecond = nano !== undefined ? Math.floor(Number(nano) / 1_000_000) : 0

    if (![year, month, day, hour, minute, second, millisecond].every(Number.isFinite)) {
        return null
    }

    return new Date(
        Number(year),
        Number(month) - 1,
        Number(day),
        Number(hour),
        Number(minute),
        Number(second),
        Number(millisecond),
    )
}

export function toDate(value: unknown): Date | null {
    if (value === null || value === undefined || value === '')
        return null

    if (value instanceof Date) {
        return Number.isNaN(value.getTime()) ? null : value
    }

    if (Array.isArray(value)) {
        return parseFromArray(value.map(item => Number(item)))
    }

    if (typeof value === 'number') {
        if (!Number.isFinite(value))
            return null
        const asMs = value > 1e12 ? value : value * 1000
        const date = new Date(asMs)
        return Number.isNaN(date.getTime()) ? null : date
    }

    if (typeof value !== 'string')
        return null

    const text = value.trim()
    if (!text)
        return null

    const numericPattern = /^\d{10,13}$/
    if (numericPattern.test(text)) {
        return toDate(Number(text))
    }

    const csvPattern = /^\d{4},\d{1,2},\d{1,2},\d{1,2},\d{1,2},\d{1,2}(?:,\d{1,9})?$/
    if (csvPattern.test(text)) {
        const items = text.split(',').map(item => Number(item))
        return parseFromArray(items)
    }

    if (text.startsWith('[') && text.endsWith(']')) {
        try {
            const parsed = JSON.parse(text)
            if (Array.isArray(parsed)) {
                return parseFromArray(parsed.map(item => Number(item)))
            }
        }
        catch {
            return null
        }
    }

    const normalized = text.includes(' ') && !text.includes('T')
        ? text.replace(' ', 'T')
        : text

    const date = new Date(normalized)
    return Number.isNaN(date.getTime()) ? null : date
}

export function formatDateTime(value: unknown, options?: {
    withMilliseconds?: boolean
    fallback?: string
}): string {
    const fallback = options?.fallback ?? '-'
    const date = toDate(value)
    if (!date)
        return fallback

    const result = `${date.getFullYear()}.${pad2(date.getMonth() + 1)}.${pad2(date.getDate())} ${pad2(date.getHours())}:${pad2(date.getMinutes())}:${pad2(date.getSeconds())}`

    if (options?.withMilliseconds) {
        return `${result}.${pad3(date.getMilliseconds())}`
    }

    return result
}

export function formatUnixSeconds(value?: number | null, options?: { fallback?: string }) {
    if (value === null || value === undefined || Number.isNaN(Number(value))) {
        return options?.fallback ?? '-'
    }
    return formatDateTime(Number(value) * 1000, options)
}
