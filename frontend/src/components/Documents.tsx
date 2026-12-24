import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, type Doc } from '../api'
import { useAdjuster } from '../adjuster'
import { dateTime } from '../format'
import { ErrorNote, Loading } from './Feedback'

export function Documents({ claimId }: { claimId: number }) {
  const client = useQueryClient()
  const { adjusterId } = useAdjuster()
  const docs = useQuery({ queryKey: ['documents', claimId], queryFn: () => api<Doc[]>(`/claims/${claimId}/documents`) })
  const upload = useMutation({
    mutationFn: (file: File) => {
      const body = new FormData()
      body.append('file', file)
      return api<Doc>(`/claims/${claimId}/documents`, { method: 'POST', body, adjusterId })
    },
    onSuccess: () => {
      client.invalidateQueries({ queryKey: ['documents', claimId] })
      client.invalidateQueries({ queryKey: ['events', claimId] })
    },
  })

  return (
    <section className="card">
      <label>
        Attach a PDF, PNG or JPEG (10 MB maximum)
        <input type="file" accept=".pdf,.png,.jpg,.jpeg" disabled={upload.isPending}
          onChange={(e) => {
            const file = e.target.files?.[0]
            if (file) upload.mutate(file)
            e.target.value = ''
          }} />
      </label>
      {upload.isPending && <p role="status">Uploading…</p>}
      <ErrorNote error={upload.error} />
      {docs.isPending && <Loading />}
      <ErrorNote error={docs.error} onRetry={docs.refetch} />
      {docs.data?.length === 0 && <p className="muted">No documents yet.</p>}
      <ul>
        {docs.data?.map((d) => (
          <li key={d.id}>
            <a href={`/api/v1/documents/${d.id}/content`}>{d.filename}</a>{' '}
            <span className="muted">{Math.ceil(d.sizeBytes / 1024)} KB, {dateTime(d.uploadedAt)}</span>
          </li>
        ))}
      </ul>
    </section>
  )
}
