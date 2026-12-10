import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ConfirmarPresencial } from './confirmar-presencial';

describe('ConfirmarPresencial', () => {
  let component: ConfirmarPresencial;
  let fixture: ComponentFixture<ConfirmarPresencial>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ConfirmarPresencial],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(ConfirmarPresencial);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
