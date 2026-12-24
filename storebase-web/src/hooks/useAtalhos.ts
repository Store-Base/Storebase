import { useContext } from 'react'
import { AtalhosContext } from '../contexts/AtalhosContext'

export function useAtalhos() {
  return useContext(AtalhosContext)
}
