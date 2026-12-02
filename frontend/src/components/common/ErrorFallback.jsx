export default function Fallback({ error, resetError }) {
  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center px-6 py-12 text-center">
      <div className="max-w-md rounded-2xl border border-stone-200 bg-white p-8 shadow-sm">
        <h1 className="text-xl font-semibold text-stone-900">Ứng dụng gặp sự cố</h1>
        <p className="mt-2 text-sm text-stone-600">
          Đội ngũ kỹ thuật đã được thông báo. Vui lòng thử tải lại trang hoặc thao tác lại sau ít phút.
        </p>
        <button
          type="button"
          onClick={resetError}
          className="mt-6 rounded-full bg-stone-900 px-5 py-2.5 text-sm font-medium text-white hover:bg-stone-800"
        >
          Thử lại
        </button>
        {import.meta.env.DEV && error && (
          <details className="mt-4 text-left">
            <summary className="cursor-pointer text-xs text-stone-500">Chi tiết kỹ thuật (Dev)</summary>
            <pre className="mt-2 overflow-auto rounded bg-stone-100 p-2 text-xs text-red-700">
              {String(error)}
            </pre>
          </details>
        )}
      </div>
    </div>
  );
}
