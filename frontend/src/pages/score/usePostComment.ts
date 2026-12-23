import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api/client'
import { autoCorrect } from './spelling'

/** Posts a free-standing comment that viewers see at once, without waiting for the next ball. */
export function usePostComment(matchId: number, onSent: () => void) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (text: string) =>
      api(`/api/matches/${matchId}/comments`, { method: 'POST', body: { text: autoCorrect(text) } }),
    onSuccess: () => {
      onSent()
      return queryClient.invalidateQueries({ queryKey: ['comments', matchId] })
    },
  })
}
