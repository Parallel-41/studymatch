import type { AreaCode, ProfileConfidence } from '../../api/types'
import type { BadgeTone } from '../../components/ui'
import { messages } from '../../i18n/messages'

export const AREA_ORDER: readonly AreaCode[] = ['PROG', 'DB', 'WEB', 'QUAL', 'MATH', 'SOFT']

/** Fixed hex colours matching --color-area-* in theme.css. */
export const AREA_COLORS: Record<AreaCode, string> = {
  PROG: '#19b6f0',
  DB: '#a78bfa',
  WEB: '#34d399',
  QUAL: '#fbbf24',
  MATH: '#f472b6',
  SOFT: '#fb923c',
}

export function isAreaCode(code: string): code is AreaCode {
  return (AREA_ORDER as readonly string[]).includes(code)
}

export function areaColor(code: string): string {
  return isAreaCode(code) ? AREA_COLORS[code] : '#19b6f0'
}

export function areaLabel(code: string, fallbackName?: string): string {
  if (isAreaCode(code)) {
    return messages.areas[code]
  }
  return fallbackName ?? code
}

export function confidenceFromScore(level: number | null, confidence?: number): ProfileConfidence | null {
  if (level === null || confidence === undefined || confidence <= 0) {
    return null
  }
  if (confidence >= 0.67) {
    return 'HIGH'
  }
  return confidence >= 0.34 ? 'MEDIUM' : 'LOW'
}

export function confidenceText(confidence: ProfileConfidence | null): string {
  return messages.studentArea.confidence[confidence ?? 'NONE']
}

export function confidenceTone(confidence: ProfileConfidence | null): BadgeTone {
  if (confidence === 'HIGH') return 'ok'
  if (confidence === 'MEDIUM') return 'accent'
  if (confidence === 'LOW') return 'warn'
  return 'neutral'
}
