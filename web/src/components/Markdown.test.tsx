import { render, screen } from '@testing-library/react'
import { expect, test } from 'vitest'
import { Markdown } from './Markdown'

test('bold, italic, lists and links are shown, and paragraphs are kept apart', () => {
  const { container } = render(
    <Markdown text={'Why **Novo**, _briefly_:\n\n- cheap\n- growing\n\n1. buy\n2. wait\n\nMore at [their report](https://novonordisk.com).'} />,
  )

  expect(screen.getByText('Novo', { selector: 'strong' })).toBeInTheDocument()
  expect(screen.getByText('briefly', { selector: 'em' })).toBeInTheDocument()
  expect(container.querySelectorAll('ul li')).toHaveLength(2)
  expect(container.querySelectorAll('ol li')).toHaveLength(2)
  expect(container.querySelectorAll('p')).toHaveLength(2)
  const link = screen.getByRole('link', { name: 'their report' })
  expect(link).toHaveAttribute('href', 'https://novonordisk.com')
  expect(link).toHaveAttribute('rel', 'noopener noreferrer nofollow')
})

test('HTML and links that aren\'t http stay plain text', () => {
  const { container } = render(
    <Markdown text={'<img src=x onerror="alert(1)"> [click](javascript:alert(1)) snake_case_name'} />,
  )

  expect(container.querySelector('img')).toBeNull()
  expect(screen.queryByRole('link')).not.toBeInTheDocument()
  expect(container.textContent).toBe('<img src=x onerror="alert(1)"> [click](javascript:alert(1)) snake_case_name')
})
