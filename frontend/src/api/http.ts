import axios from 'axios'
import { apiBaseUrl } from '@/config/env'

export function createHttpClient() {
  return axios.create({
    baseURL: apiBaseUrl,
    timeout: 12_000,
    allowAbsoluteUrls: false,
    headers: { Accept: 'application/json' },
  })
}
