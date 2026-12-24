import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api, ApiError, type ClaimDetail } from './api'
import { useAdjuster } from './adjuster'
import { useNotify } from './notify'

/** A versioned write to a claim: refreshes on success, and reloads the claim on a conflict. */
export function useClaimAction<V>(
  claimId: number,
  path: string,
  method: 'POST' | 'PUT',
  success: (claim: ClaimDetail, sent: V) => string,
  onDone?: () => void,
) {
  const client = useQueryClient()
  const { adjusterId } = useAdjuster()
  const notify = useNotify()
  return useMutation({
    mutationFn: (body: V) => api<ClaimDetail>(`/claims/${claimId}/${path}`, { method, body, adjusterId }),
    onSuccess: (claim, sent) => {
      notify(success(claim, sent))
      client.setQueryData(['claim', claimId], claim)
      client.invalidateQueries({ queryKey: ['events', claimId] })
      client.invalidateQueries({ queryKey: ['claims'] })
      onDone?.()
    },
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) {
        client.invalidateQueries({ queryKey: ['claim', claimId] })
      }
    },
  })
}
