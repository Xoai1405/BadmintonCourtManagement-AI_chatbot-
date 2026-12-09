
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";

const markdownComponents = {
  h1: ({ children }) => (
    <h1 className="mb-2 mt-3 text-base font-bold text-slate-800 first:mt-0">
      {children}
    </h1>
  ),

  h2: ({ children }) => (
    <h2 className="mb-2 mt-3 text-sm font-bold text-slate-800 first:mt-0">
      {children}
    </h2>
  ),

  h3: ({ children }) => (
    <h3 className="mb-1.5 mt-3 text-sm font-semibold text-slate-800 first:mt-0">
      {children}
    </h3>
  ),

  p: ({ children }) => (
    <p className="mb-2 last:mb-0 break-words leading-relaxed">
      {children}
    </p>
  ),

  ul: ({ children }) => (
    <ul className="my-2 list-disc space-y-1 pl-5">
      {children}
    </ul>
  ),

  ol: ({ children }) => (
    <ol className="my-2 list-decimal space-y-1 pl-5">
      {children}
    </ol>
  ),

  li: ({ children }) => (
    <li className="pl-0.5">
      {children}
    </li>
  ),

  strong: ({ children }) => (
    <strong className="font-semibold text-slate-800">
      {children}
    </strong>
  ),

  em: ({ children }) => (
    <em className="italic">
      {children}
    </em>
  ),

  del: ({ children }) => (
    <del className="text-slate-400">
      {children}
    </del>
  ),

  a: ({ href, children }) => (
    <a
      href={href}
      target="_blank"
      rel="noopener noreferrer"
      className="font-medium text-emerald-700 underline decoration-emerald-300 underline-offset-2 hover:text-emerald-900"
    >
      {children}
    </a>
  ),

  blockquote: ({ children }) => (
    <blockquote className="my-2 border-l-4 border-emerald-300 bg-emerald-50 py-2 pl-3 pr-2 text-slate-600">
      {children}
    </blockquote>
  ),

  hr: () => (
    <hr className="my-3 border-slate-200" />
  ),

  // Inline code và code trong khối riêng.
  code: ({ className, children }) => {
    const isBlock = Boolean(className);

    return isBlock ? (
      <code className="block font-mono text-xs leading-relaxed text-slate-100">
        {children}
      </code>
    ) : (
      <code className="rounded bg-slate-100 px-1 py-0.5 font-mono text-[0.85em] text-emerald-700">
        {children}
      </code>
    );
  },

  pre: ({ children }) => (
    <pre className="my-3 max-w-full overflow-x-auto rounded-lg bg-slate-900 p-3">
      {children}
    </pre>
  ),

  // Bảng giá hoặc bảng so sánh.
  table: ({ children }) => (
    <div className="my-3 max-w-full overflow-x-auto rounded-lg border border-slate-200">
      <table className="w-full border-collapse text-left text-xs">
        {children}
      </table>
    </div>
  ),

  thead: ({ children }) => (
    <thead className="bg-emerald-50 text-slate-700">
      {children}
    </thead>
  ),

  tbody: ({ children }) => (
    <tbody className="divide-y divide-slate-100">
      {children}
    </tbody>
  ),

  tr: ({ children }) => (
    <tr className="border-b border-slate-100 last:border-0">
      {children}
    </tr>
  ),

  th: ({ children }) => (
    <th className="whitespace-nowrap px-3 py-2 font-semibold">
      {children}
    </th>
  ),

  td: ({ children }) => (
    <td className="px-3 py-2 align-top">
      {children}
    </td>
  ),

  // Không tải hình ảnh từ URL do AI tự sinh.
  img: () => null,
};

export default function ChatbotMessage({ content }) {
  return (
    <div className="min-w-0 text-sm leading-relaxed text-slate-700">
      <ReactMarkdown
        remarkPlugins={[remarkGfm]}
        components={markdownComponents}
      >
        {content || ""}
      </ReactMarkdown>
    </div>
  );
}
