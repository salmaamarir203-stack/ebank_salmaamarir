import { HttpDownloadProgressEvent, HttpEventType, HttpResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { MarkdownComponent } from 'ngx-markdown';
import { filter } from 'rxjs';

@Component({
  selector: 'app-bot',
  imports: [FormsModule, MarkdownComponent],
  templateUrl: './bot.html',
  styleUrl: './bot.css'
})
export class Bot {
  private readonly http = inject(HttpClient);
  query = '';
  response = '';
  question = '';
  loading = false;
  streaming = false;
  error = '';

  send(): void {
    const query = this.query.trim();
    if (!query) return;

    this.question = query;
    this.response = '';
    this.error = '';
    this.loading = true;
    this.streaming = false;
    this.http
      .get('http://localhost:9999/EBANK-BOT/chat', {
        params: { query },
        responseType: 'text'
      })
      .subscribe({
        next: response => this.response = response,
        error: () => {
          this.error = 'Impossible de joindre le chatbot.';
          this.loading = false;
        },
        complete: () => this.loading = false
      });
  }

  sendStream(): void {
    const query = this.query.trim();
    if (!query) return;

    this.question = query;
    this.response = '';
    this.error = '';
    this.loading = true;
    this.streaming = true;
    let received = '';
    let pending = '';

    this.http.get('http://localhost:9999/EBANK-BOT/chatStream', {
      params: { query },
      observe: 'events',
      reportProgress: true,
      responseType: 'text'
    }).pipe(filter(event => event.type === HttpEventType.DownloadProgress
      || event.type === HttpEventType.Response))
      .subscribe({
        next: event => {
          if (event.type === HttpEventType.DownloadProgress) {
            const text = (event as HttpDownloadProgressEvent).partialText ?? '';
            const delta = text.slice(received.length);
            received = text;
            pending += delta;
            const frames = pending.split(/\r?\n\r?\n/);
            pending = frames.pop() ?? '';
            this.response += frames
              .flatMap(frame => frame.split(/\r?\n/))
              .filter(line => line.startsWith('data:'))
              .map(line => line.slice(5) || '\n')
              .join('');
          } else if (event instanceof HttpResponse) {
            const finalFrame = pending.split(/\r?\n/);
            this.response += finalFrame
              .filter(line => line.startsWith('data:'))
              .map(line => line.slice(5) || '\n')
              .join('');
            this.loading = false;
            this.streaming = false;
          }
        },
        error: () => {
          this.error = 'Impossible de joindre le chatbot.';
          this.loading = false;
          this.streaming = false;
        }
      });
  }
}
