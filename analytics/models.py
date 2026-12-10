from django.db import models


class Customer(models.Model):
    cust_id = models.BigAutoField(primary_key=True)
    company_name = models.CharField(max_length=120)
    region = models.CharField(max_length=40)
    created_at = models.DateField()

    class Meta:
        db_table = "customers"


class Order(models.Model):
    order_id = models.BigAutoField(primary_key=True)
    customer = models.ForeignKey(
        Customer,
        db_column="cust_id",
        on_delete=models.PROTECT,
        related_name="orders",
    )
    order_date = models.DateField()
    net_amt = models.DecimalField(max_digits=12, decimal_places=2)
    status = models.CharField(max_length=24)

    class Meta:
        db_table = "orders"
